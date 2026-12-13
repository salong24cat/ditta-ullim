package com.wavepocket.radio

import android.content.Context
import android.util.Base64
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DefaultDataSource
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import java.io.IOException
import java.net.URI
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore

data class SmbServer(val id:String=UUID.randomUUID().toString(), val name:String, val host:String, val share:String, val username:String, val domain:String="", val port:Int=445)
data class SmbEntry(val name:String,val path:String,val isDirectory:Boolean,val sizeBytes:Long)
data class SmbTrack(val server:SmbServer,val remotePath:String,val title:String,val sizeBytes:Long,val mimeType:String="audio/*")

/** SMB connection lifecycle is per operation. SMB2/3 is negotiated by SMBJ; no legacy SMB1 fallback. */
class SmbMediaClient {
    private fun <T> withShare(server:SmbServer,password:String,block:(DiskShare)->T):T {
        require(server.port in 1..65535 && server.host.isNotBlank() && server.share.isNotBlank())
        val client=SMBClient()
        try {
            val connection=client.connect(server.host,server.port)
            val session=connection.authenticate(AuthenticationContext(server.username,password.toCharArray(),server.domain.ifBlank { null }))
            val share=session.connectShare(server.share) as? DiskShare ?: throw IOException("SMB 디스크 공유가 아닙니다.")
            return block(share)
        } catch(e:Exception) { throw IOException("SMB 연결 또는 요청에 실패했습니다.",e) }
        finally { runCatching { client.close() } }
    }
    fun list(server:SmbServer,password:String,path:String):List<SmbEntry> = withShare(server,password) { share ->
        val clean=cleanPath(path)
        share.list(clean).mapNotNull { info ->
            val name=info.fileName
            if(name.isBlank()||name=="."||name==".."||name.contains('/')||name.contains('\\')) null else {
                val dir=(info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                val child=if(path.isBlank()) name else "${path.replace('\\','/')}/$name"
                if (dir || audioMimeTypeForFileName(name) != null) SmbEntry(name,child,dir,info.endOfFile) else null
            }
        }.sortedWith(compareBy<SmbEntry>({!it.isDirectory},{it.name.lowercase()}))
    }
    @androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
    fun dataSourceFactory(server:SmbServer,password:String):DataSource.Factory = DataSource.Factory { SmbDataSource(server,password) }
    fun mediaItemUri(server:SmbServer,path:String):android.net.Uri {
        val parts=pathParts(path)
        require(parts.isNotEmpty()) { "SMB 파일 경로가 비어 있습니다." }
        return android.net.Uri.Builder().scheme("smb").authority(server.id).apply { parts.forEach(::appendPath) }.build()
    }
    private fun pathParts(path:String):List<String> {
        require(path.isNotBlank() && !path.startsWith('/') && !path.startsWith('\\')) { "잘못된 SMB 경로입니다." }
        val parts=path.replace('\\','/').split('/')
        require(parts.none { it.isBlank() || it=="." || it==".." }) { "잘못된 SMB 경로입니다." }
        return parts
    }
    private fun cleanPath(path:String):String {
        return if(path.isBlank()) "" else pathParts(path).joinToString("\\")
    }
    internal fun open(server:SmbServer,password:String,path:String):RemoteFile {
        val client=SMBClient(); try {
            val conn=client.connect(server.host,server.port)
            val session=conn.authenticate(AuthenticationContext(server.username,password.toCharArray(),server.domain.ifBlank { null }))
            val share=session.connectShare(server.share) as DiskShare
            val file=share.openFile(cleanPath(path),EnumSet.of(AccessMask.GENERIC_READ),null,SMB2ShareAccess.ALL,SMB2CreateDisposition.FILE_OPEN,null)
            val length=file.fileInformation.standardInformation.endOfFile
            return RemoteFile(client,file,length)
        } catch(e:Exception) { client.close(); throw IOException("SMB 오디오 파일을 열지 못했습니다.",e) }
    }
    internal data class RemoteFile(val client:SMBClient,val file:File,val length:Long):AutoCloseable { override fun close(){runCatching{file.close()};runCatching{client.close()}} }
}

/** Routes smb://<server-id>/<share-relative-path>; all other schemes keep the normal Media3 path. */
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class SmbRoutingDataSourceFactory(
    private val fallback:DataSource.Factory,
    private val store:SmbCredentialStore
):DataSource.Factory {
    constructor(context:Context, upstream:DataSource.Factory):this(DefaultDataSource.Factory(context,upstream),SmbCredentialStore(context))
    override fun createDataSource():DataSource = object:DataSource {
        private var active:DataSource?=null
        private val listeners=mutableListOf<TransferListener>()
        override fun addTransferListener(listener:TransferListener) { listeners+=listener; active?.addTransferListener(listener) }
        override fun open(dataSpec:DataSpec):Long {
            val uri=dataSpec.uri
            val selected:DataSource
            if(!uri.scheme.equals("smb",true)) selected=fallback.createDataSource() else {
                require(uri.userInfo==null && uri.port==-1 && uri.query==null && uri.fragment==null) { "잘못된 SMB 재생 URI입니다." }
                val id=uri.host?.takeIf{it.isNotBlank()} ?: throw IOException("SMB 서버 ID가 없습니다.")
                val server=store.allServers().firstOrNull{it.id==id} ?: throw IOException("저장된 SMB 서버를 찾을 수 없습니다.")
                val password=store.password(id) ?: throw IOException("저장된 SMB 인증 정보를 복구할 수 없습니다. 서버를 다시 등록하세요.")
                selected=SmbDataSource(server,password)
            }
            active=selected
            listeners.forEach(selected::addTransferListener)
            return try { selected.open(dataSpec) } catch(e:Exception) { active=null; runCatching{selected.close()}; throw e }
        }
        override fun read(buffer:ByteArray,offset:Int,length:Int):Int=active?.read(buffer,offset,length) ?: throw IOException("DataSource가 열리지 않았습니다.")
        override fun getUri():android.net.Uri?=active?.uri
        override fun close(){try{active?.close()}finally{active=null}}
    }
}

/** Media3 invokes open/read/close off the UI thread. Reads use SMB file offsets for seek; no whole-file staging. */
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
private class SmbDataSource(private val server:SmbServer,private val password:String):DataSource {
    private var listener:TransferListener?=null; private var remote:SmbMediaClient.RemoteFile?=null; private var uri:android.net.Uri?=null
    private var position=0L; private var end=Long.MAX_VALUE; private val closed=AtomicBoolean(true)
    override fun addTransferListener(transferListener:TransferListener){listener=transferListener}
    override fun open(dataSpec:DataSpec):Long {
        close(); closed.set(false)
        try {
            val u=dataSpec.uri
            if(!u.scheme.equals("smb",true)||u.host!=server.id||u.userInfo!=null||u.query!=null||u.fragment!=null) throw IOException("잘못된 SMB 재생 URI입니다.")
            val path=u.pathSegments.joinToString("/")
            if(path.isBlank()||path.startsWith('/')||path.split('/').any{it=="."||it==".."||it.isBlank()}) throw IOException("잘못된 SMB 파일 경로입니다.")
            val opened=SmbMediaClient().open(server,password,path)
            remote=opened; uri=dataSpec.uri; position=dataSpec.position
            if(position<0||position>opened.length || (dataSpec.length!=C.LENGTH_UNSET.toLong()&&dataSpec.length<0)) throw DataSourceException("잘못된 seek 또는 길이",DataSourceException.POSITION_OUT_OF_RANGE)
            end=if(dataSpec.length==C.LENGTH_UNSET.toLong()) opened.length else minOf(opened.length,if(Long.MAX_VALUE-position<dataSpec.length)Long.MAX_VALUE else position+dataSpec.length)
            listener?.onTransferInitializing(this,dataSpec,false); listener?.onTransferStart(this,dataSpec,false)
            return end-position
        } catch(e:Exception){close();if(e is IOException)throw e;throw IOException("SMB 스트림 시작 실패",e)}
    }
    override fun read(buffer:ByteArray,offset:Int,length:Int):Int {
        if(offset<0||length<0||offset>buffer.size-length) throw IndexOutOfBoundsException("Invalid buffer range")
        if(length==0)return 0
        if(closed.get()) throw IOException("SMB 스트림이 닫혔습니다.")
        if(position>=end)return C.RESULT_END_OF_INPUT
        val count=minOf(length.toLong(),end-position).toInt()
        try {
            val chunk=ByteArray(minOf(count,64*1024))
            val got=remote?.file?.read(chunk,position) ?: throw IOException("SMB 연결이 종료되었습니다.")
            if(got<=0)throw IOException("SMB 파일이 예상보다 일찍 끝났습니다.")
            val copied=minOf(got,chunk.size,count); System.arraycopy(chunk,0,buffer,offset,copied)
            position+=copied; listener?.onBytesTransferred(this,DataSpec(uri!!),false,copied); return copied
        } catch(e:Exception){throw IOException("SMB 스트림 읽기 실패 (offset=$position)",e)}
    }
    override fun getUri():android.net.Uri?=uri
    override fun close(){if(closed.compareAndSet(false,true)){try{remote?.close()}finally{remote=null;uri=null;position=0;end=Long.MAX_VALUE}}}
}

/** Server metadata is private app data; passwords use Android Keystore AES-GCM and are never serialized with servers. */
class SmbCredentialStore(context:Context) {
    private val prefs=context.applicationContext.getSharedPreferences("smb_credentials_v1",Context.MODE_PRIVATE)
    private val servers=context.applicationContext.getSharedPreferences("smb_servers_v1",Context.MODE_PRIVATE)
    fun savePassword(id:String,password:String){require(id.isNotBlank());val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());val bytes=c.iv+c.doFinal(password.toByteArray(Charsets.UTF_8));prefs.edit().putString(id,Base64.encodeToString(bytes,Base64.NO_WRAP)).apply()}
    fun password(id:String):String?=runCatching{val encoded=prefs.getString(id,null)?:return null;val b=Base64.decode(encoded,Base64.NO_WRAP);require(b.size>=28);val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b,0,12));String(c.doFinal(b,12,b.size-12),Charsets.UTF_8)}.getOrNull()
    fun remove(id:String){prefs.edit().remove(id).apply();servers.edit().remove(id).apply()}
    fun saveServer(s:SmbServer){val fields=listOf(s.name,s.host,s.share,s.username,s.domain,s.port.toString());servers.edit().putString(s.id,Base64.encodeToString(fields.joinToString("\u0000").toByteArray(),Base64.NO_WRAP)).apply()}
    fun allServers():List<SmbServer> = servers.all.mapNotNull { (id,value)->runCatching{val f=String(Base64.decode(value as String,Base64.NO_WRAP)).split('\u0000');SmbServer(id,f[0],f[1],f[2],f[3],f[4],f[5].toInt())}.getOrNull() }.sortedBy{it.name}
    private fun key():SecretKey {val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)};(ks.getKey("ditta_smb_aes_gcm",null) as? SecretKey)?.let{return it};return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder("ditta_smb_aes_gcm",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())}.generateKey()}
}
