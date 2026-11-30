package com.phaize.companion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormat=DateTimeFormatter.ofPattern("MMM d, HH:mm")
/** Shows an ISO timestamp in the phone's time zone; anything else is shown as it came. */
fun shortTime(ts:String):String=try{timeFormat.format(Instant.parse(ts).atZone(ZoneId.systemDefault()))}catch(_:Exception){ts}

/** Splits a message into plain text and fenced code, in order. */
fun splitFences(text:String):List<Pair<Boolean,String>>{
 val out=ArrayList<Pair<Boolean,String>>()
 val parts=text.split("```")
 parts.forEachIndexed{i,part->
  if(i%2==1){
   // A leading language tag such as "js" sits on the first line of the fence.
   val body=part.substringAfter('\n',part).trim('\n')
   if(body.isNotEmpty())out.add(true to body)
  }else if(part.isNotBlank())out.add(false to part.trim('\n'))
 }
 return out
}

private fun agentColour(agentId:String):Color=when(agentId){"codex"->Color(0xFF7FB6FF);"claude"->Color(0xFFE8A27A);else->Pal.accent}

@Composable private fun Avatar(label:String,colour:Color){
 Box(Modifier.size(40.dp).clip(CircleShape).background(colour.copy(alpha=.16f)).border(1.dp,colour.copy(alpha=.7f),CircleShape),contentAlignment=Alignment.Center){
  Text(label.take(1).uppercase(),color=colour,fontWeight=FontWeight.Bold)
 }
}

@Composable private fun ChatRow(index:Int,c:ChatSummary,onOpen:()->Unit){
 val colour=agentColour(c.agentId)
 Glass(Modifier.enter(index).pressable(onOpen)){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
   Avatar(c.title,colour)
   Column(Modifier.weight(1f)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
     Text(c.title,color=Pal.text,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f,fill=false))
     if(c.working)Tag("Working",Pal.green) else Info(shortTime(c.updatedAt))
    }
    Text(c.preview,color=Pal.muted,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
    Info("${c.messageCount} message${if(c.messageCount==1)"" else "s"}")
   }
   Icon(Icons.Outlined.ChevronRight,null,tint=Pal.accent)
  }
 }
}

@Composable private fun CodeBlock(code:String){
 val shape=RoundedCornerShape(12.dp)
 Box(Modifier.fillMaxWidth().clip(shape).background(Color.Black.copy(alpha=.38f)).border(1.dp,Pal.border,shape).horizontalScroll(rememberScrollState()).padding(10.dp)){
  Text(code,color=Pal.text,fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)
 }
}

@Composable private fun Bubble(index:Int,m:ChatMessage){
 if(m.role=="system"){
  Box(Modifier.fillMaxWidth().enter(index),contentAlignment=Alignment.Center){
   Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Pal.panel).border(1.dp,Pal.border.copy(alpha=.5f),RoundedCornerShape(12.dp)).padding(horizontal=12.dp,vertical=6.dp)){
    Text(m.text,color=Pal.muted,style=MaterialTheme.typography.labelMedium)
   }
  }
  return
 }
 val mine=m.role=="user"
 val shape=RoundedCornerShape(topStart=18.dp,topEnd=18.dp,bottomStart=if(mine)18.dp else 4.dp,bottomEnd=if(mine)4.dp else 18.dp)
 val fill=if(mine)Brush.verticalGradient(listOf(Pal.accent.copy(alpha=.26f),Pal.accent.copy(alpha=.12f))) else Brush.verticalGradient(listOf(Pal.panelHi,Pal.panel))
 Row(Modifier.fillMaxWidth().enter(index),horizontalArrangement=if(mine)Arrangement.End else Arrangement.Start){
  Column(Modifier.widthIn(max=330.dp),horizontalAlignment=if(mine)Alignment.End else Alignment.Start){
   Text(m.speaker.ifBlank{if(mine)"You" else "Agent"},color=if(mine)Pal.accent else Pal.muted,style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(horizontal=6.dp,vertical=2.dp))
   Column(Modifier.clip(shape).background(fill).border(1.dp,if(mine)Pal.accent.copy(alpha=.55f) else Pal.border,shape).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    SelectionContainer{
     Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
      splitFences(m.text).forEach{(code,body)->
       if(code)CodeBlock(body) else Text(body,color=Pal.text,style=MaterialTheme.typography.bodyMedium)
      }
     }
    }
   }
   Info(shortTime(m.timestamp))
  }
 }
}

@Composable private fun Conversation(chat:ChatSummary,chats:List<ChatSummary>,messages:List<ChatMessage>,loading:Boolean,working:Boolean,approvals:List<Approval>,onApproval:((Approval,Boolean)->Unit)?,onSend:((String)->Unit)?,onSelect:(ChatSummary)->Unit,onBack:()->Unit){
 BackHandler(onBack=onBack)
 val state=rememberLazyListState()
 LaunchedEffect(messages.size){if(messages.isNotEmpty())state.animateScrollToItem(messages.size)}
 Column(Modifier.fillMaxSize()){
  Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
   IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"Back to chats",tint=Pal.accent)}
   Avatar(chat.title,agentColour(chat.agentId))
   Column(Modifier.padding(start=10.dp)){
    Text(chat.title,color=Pal.text,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){if(working){LiveDot(true);Text("Working now",color=Pal.green,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)}else Info(if(loading)"Updating…" else "Read only")}
   }
  }
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=12.dp,vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   chats.forEach{item->FilterChip(selected=item.id==chat.id,onClick={onSelect(item)},label={Text(item.title,maxLines=1)})}
  }
  if(chat.id=="room"&&approvals.isNotEmpty())LazyColumn(Modifier.fillMaxWidth().heightIn(max=188.dp),contentPadding=PaddingValues(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   itemsIndexed(approvals,key={_,a->"chat-approval-${a.roomId}-${a.id}"}){_,a->Glass{
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){Icon(Icons.Outlined.Shield,null,tint=Pal.amber,modifier=Modifier.size(20.dp));Text("Permission Request",color=Pal.amber,fontWeight=FontWeight.Bold);Info("${a.agentId} · ${a.risk}")}
    Text(a.title,color=Pal.text,fontWeight=FontWeight.SemiBold);Text(a.resource,color=Pal.accent,style=MaterialTheme.typography.bodySmall);Info(a.detail)
    if(onApproval!=null)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     androidx.compose.material3.OutlinedButton(onClick={onApproval(a,false)},modifier=Modifier.weight(1f)){Text("Deny")}
     Button(onClick={onApproval(a,true)},modifier=Modifier.weight(1f)){Text("Approve Once")}
    }
   }}
  }
  LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=state,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   itemsIndexed(messages,key={i,m->m.id.ifBlank{"i$i"}+i}){i,m->Bubble(i-(messages.size-8).coerceAtLeast(0),m)}
   item{Info(if(onSend==null)"You are viewing this conversation. Turn on Phone controls on your PC to reply from here." else "Messages you send here go to the desktop as you.")}
  }
  if(onSend!=null){
   var draft by remember{mutableStateOf("")}
   Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    OutlinedTextField(draft,{draft=it.take(1000)},label={Text("Message")},modifier=Modifier.weight(1f),maxLines=4)
    Button(onClick={onSend(draft.trim());draft=""},enabled=draft.isNotBlank()){Text("Send")}
   }
  }
 }
}

/** The chats tab: a list of conversations, then a read-only conversation view that slides in. */
@Composable fun ChatsPage(banner:String?,chats:List<ChatSummary>,open:ChatSummary?,messages:List<ChatMessage>,loading:Boolean,workingIds:Set<String>,approvals:List<Approval> = emptyList(),onApproval:((Approval,Boolean)->Unit)?=null,onSend:((ChatSummary,String)->Unit)?,onOpen:(ChatSummary)->Unit,onBack:()->Unit){
 val on=LocalAnim.current
 AnimatedContent(targetState=open,transitionSpec={
  if(!on)EnterTransition.None togetherWith ExitTransition.None
  else if(targetState!=null)(fadeIn(tween(240))+slideInHorizontally(tween(300,easing=FastOutSlowInEasing)){it/6}) togetherWith (fadeOut(tween(140))+slideOutHorizontally(tween(260)){-it/8})
  else (fadeIn(tween(240))+slideInHorizontally(tween(300,easing=FastOutSlowInEasing)){-it/6}) togetherWith (fadeOut(tween(140))+slideOutHorizontally(tween(260)){it/8})
 },label="chat"){current->
  if(current!=null)Conversation(current,chats,messages,loading,current.id in workingIds,approvals,onApproval,if(onSend==null)null else {text->onSend(current,text)},onOpen,onBack)
  else LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
   if(banner!=null)item{Glass(Modifier.enter(0)){Text(banner,color=Pal.amber,style=MaterialTheme.typography.bodySmall)}}
   if(chats.isEmpty())item{Info("No conversations to show.")}
   itemsIndexed(chats,key={_,c->c.id}){i,c->ChatRow(i+1,c){onOpen(c)}}
  }
 }
}
