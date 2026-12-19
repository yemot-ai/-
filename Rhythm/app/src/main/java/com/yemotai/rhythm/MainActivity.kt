package com.yemotai.rhythm
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class LocalTrack(val title:String,val artist:String,val uri:Uri)
class MainActivity:ComponentActivity() {
 private var tracks by mutableStateOf<List<LocalTrack>>(emptyList())
 private var nowPlaying by mutableStateOf<LocalTrack?>(null)
 private lateinit var player: ExoPlayer
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){ if(it) scanAudio() }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  player=ExoPlayer.Builder(this).build()
  val p=if(Build.VERSION.SDK_INT>=33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
  if(ContextCompat.checkSelfPermission(this,p)==PackageManager.PERMISSION_GRANTED) scanAudio() else permission.launch(p)
  setContent { RhythmApp(tracks,nowPlaying){ track -> nowPlaying=track; player.setMediaItem(MediaItem.fromUri(track.uri)); player.prepare(); player.play() } }
 }
 override fun onDestroy(){ player.release(); super.onDestroy() }
 private fun scanAudio(){
  val out=mutableListOf<LocalTrack>(); val collection=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
  val projection=arrayOf(MediaStore.Audio.Media.TITLE,MediaStore.Audio.Media.ARTIST,MediaStore.Audio.Media._ID)
  contentResolver.query(collection,projection,"${MediaStore.Audio.Media.IS_MUSIC} != 0",null,MediaStore.Audio.Media.TITLE+" COLLATE NOCASE ASC")?.use { c ->
   val t=c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE); val a=c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST); val id=c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
   while(c.moveToNext()) out+=LocalTrack(c.getString(t)?:"ללא שם",c.getString(a)?:"אמן לא ידוע",Uri.withAppendedPath(collection,c.getLong(id).toString()))
  }; tracks=out
 }
}
@Composable private fun RhythmApp(tracks:List<LocalTrack>,nowPlaying:LocalTrack?,onPlay:(LocalTrack)->Unit){
 val coral=Color(0xFFFF647C); val bg=Color(0xFF080D18)
 MaterialTheme(colorScheme=darkColorScheme(primary=coral,background=bg,surface=Color(0xFF111A2B))){
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
   Scaffold(containerColor=bg,bottomBar={NavigationBar(containerColor=Color(0xFF101827)){
    listOf("בית" to Icons.Default.Home,"טעימות" to Icons.Default.AutoAwesome,"ספרייה" to Icons.Default.LibraryMusic,"תיקיות" to Icons.Default.Folder,"זמרים" to Icons.Default.People).forEachIndexed{i,item->NavigationBarItem(selected=i==2,onClick={},icon={Icon(item.second,null)},label={Text(item.first,fontSize=10.sp)})}
   }}){pad->Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF14213A),bg))).padding(pad).padding(horizontal=18.dp)){
    Spacer(Modifier.height(22.dp)); Text("RHYTHM",color=coral,fontSize=13.sp,fontWeight=FontWeight.Bold,letterSpacing=4.sp)
    Text("המוזיקה שלך. בקצב שלך.",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(22.dp)); Row(verticalAlignment=Alignment.CenterVertically){Text("הספרייה שלי",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));Text("${tracks.size} שירים",color=Color.LightGray,fontSize=12.sp)}
    Spacer(Modifier.height(12.dp))
    if(nowPlaying!=null) Surface(color=Color(0xFF202B43),shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().padding(bottom=10.dp)){ Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.GraphicEq,null,tint=coral);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text("מתנגן עכשיו",color=coral,fontSize=11.sp);Text(nowPlaying.title,color=Color.White,fontWeight=FontWeight.Bold,maxLines=1)};Icon(Icons.Default.PlayArrow,null,tint=coral)} }
    if(tracks.isEmpty()) Surface(color=Color(0xFF18243A),shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()){
     Column(Modifier.padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.MusicNote,null,tint=coral,modifier=Modifier.size(38.dp));Text("עדיין לא נמצאו שירים",color=Color.White,fontWeight=FontWeight.Bold);Text("אפשר לאפשר גישה לקובצי שמע בהגדרות המכשיר.",color=Color.LightGray,fontSize=12.sp)}
    } else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(tracks){track->Surface(color=Color(0xFF131E31),shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.Album,null,tint=coral,modifier=Modifier.size(32.dp));Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(track.title,color=Color.White,fontWeight=FontWeight.SemiBold,maxLines=1);Text(track.artist,color=Color.LightGray,fontSize=12.sp,maxLines=1)};IconButton(onClick={onPlay(track)}){Icon(Icons.Default.PlayArrow,"נגן",tint=coral)}}}}}
   }}
  }
 }
}
