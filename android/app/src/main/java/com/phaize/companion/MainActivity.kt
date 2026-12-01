package com.phaize.companion

import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import org.json.JSONObject

private enum class Tab(val title:String,val subtitle:String,val icon:ImageVector){
 Overview("Overview","Your desktop at a glance",Icons.Outlined.Home),
 Tasks("Tasks","Manage tasks and permissions",Icons.Outlined.Checklist),
 Agents("Agents","Who is working, and on what",Icons.Outlined.Groups),
 Chat("Chat","Shared Agents Coop Chat",Icons.Outlined.ChatBubbleOutline),
 Log("Log","System events and agent activity",Icons.Outlined.Description),
 Settings("Settings","App and security configuration",Icons.Outlined.Settings)
}
/** Nothing is shown as live until a paired desktop answers: no sample agents, files, approvals or events. */
private fun emptySnapshot():Snapshot=Snapshot(0,"offline",Host("Not paired",false,"unknown","unknown",0,0),emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),0,0,0,false,false,false,0)

class MainActivity:ComponentActivity(){
 // A phaize://pair link opened from the QR (camera app) arrives here, also while the app is already running.
 private var incomingPairLink by mutableStateOf("")
 override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);incomingPairLink=intent.dataString.orEmpty()}
 override fun onCreate(savedInstanceState:Bundle?){
  // Draw behind the status and navigation bars; the header and nav bar add their own insets so nothing is hidden.
  enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
  super.onCreate(savedInstanceState)
  val prefs=UiPrefs(applicationContext)
  incomingPairLink=intent?.dataString.orEmpty()
  Pal.useTheme(prefs.theme)
  val systemReduced=AndroidSettings.Global.getFloat(contentResolver,AndroidSettings.Global.ANIMATOR_DURATION_SCALE,1f)==0f
  setContent {
   val scheme=darkColorScheme(primary=Pal.accent,onPrimary=Color(0xFF031014),background=Pal.bg,surface=Pal.panel,onSurface=Pal.text,onBackground=Pal.text,
    surfaceVariant=Pal.panelHi,onSurfaceVariant=Pal.muted,outline=Pal.border)
   val density=LocalDensity.current
   MaterialTheme(colorScheme=scheme){
    CompositionLocalProvider(LocalAnim provides (prefs.animations&&!systemReduced),LocalDensity provides Density(density.density,density.fontScale*prefs.textScale)){
     Screen(SecureConnectionStore(applicationContext),prefs,incomingPairLink)
    }
   }
  }
 }
}

@Composable
private fun StatusChip(live: Boolean, connected: Boolean) {
    val (label, color) = when {
        live -> "Live" to Pal.green
        connected -> "Connected · no live data" to Pal.amber
        else -> "Offline" to Pal.muted
    }
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = .08f))
            .border(1.dp, color.copy(alpha = .28f), shape)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LiveDot(live, color)
        Text(label, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AppHeader(tab: Tab, live: Boolean, connected: Boolean, desktop: String, lastSync: String, approvals: Int, onRefresh: () -> Unit, onApprovals: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Pal.bg)) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                Image(painterResource(R.mipmap.ic_launcher_foreground),contentDescription="phAIze logo",modifier=Modifier.size(34.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(0.dp)) {
                    Text("phAIze",color=Pal.text,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                    Text("Mobile Companion",color=Pal.muted,style=MaterialTheme.typography.labelSmall)
                }
                StatusChip(live, connected)
                IconButton(onClick = onRefresh) { Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Pal.accent) }
            }
            Row(Modifier.fillMaxWidth().padding(start=16.dp,end=12.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tab.title,modifier=Modifier.semantics { heading() },color=Pal.text,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Text(tab.subtitle,color=Pal.accent,style=MaterialTheme.typography.labelSmall)
                    Text(if(connected)"${desktop.ifBlank { "Desktop" }} · $lastSync" else "Desktop not connected",color=Pal.muted,style=MaterialTheme.typography.labelSmall,maxLines=1)
                }
                if (approvals > 0) {
                    IconButton(onClick = onApprovals) {
                        Box(contentAlignment=Alignment.TopEnd) {
                            Icon(Icons.Outlined.Shield,contentDescription="Open $approvals pending approvals",tint=Pal.accent)
                            Text(if(approvals>9)"9+" else approvals.toString(),color=Pal.bg,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,modifier=Modifier.background(Pal.amber,RoundedCornerShape(10.dp)).padding(horizontal=4.dp))
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = Pal.border)
    }
}

@Composable private fun Screen(store:SecureConnectionStore,prefs:UiPrefs,incomingInvite:String){
 val api=remember{ApiClient().also{it.lanFingerprint=store.loadLanPin()}}
 val scope=rememberCoroutineScope()
 val anim=LocalAnim.current
 val deviceId=remember{UUID.randomUUID().toString()}
 val saved=remember{store.load()}
 var base by remember{mutableStateOf(saved?.first?:"")}
 var token by remember{mutableStateOf(saved?.second?:"")}
 var lastSync by remember{mutableStateOf("Never")}
 var live by remember{mutableStateOf(false)}
 var connected by remember{mutableStateOf(false)}
 var snapshot by remember{mutableStateOf(emptySnapshot())}
 var tab by remember(incomingInvite){mutableStateOf(if(incomingInvite.startsWith("phaize://pair?"))Tab.Settings else if(saved!=null)Tab.Tasks else Tab.Overview)}
 var workView by remember{mutableStateOf("Tasks")}
 var moreView by remember(incomingInvite){mutableStateOf(if(incomingInvite.startsWith("phaize://pair?"))"Pairing" else "Settings")}
 var briefingPage by remember{mutableStateOf<ProjectBriefing?>(null)}
 var buildFeed by remember{mutableStateOf<BuildFeed?>(null)}
 var reviewPage by remember{mutableStateOf<ReviewPage?>(null)}
 var alertPage by remember{mutableStateOf<AlertPage?>(null)}
 var errorsPage by remember{mutableStateOf<ErrorPage?>(null)}
 var opsPage by remember{mutableStateOf<OpsPage?>(null)}
 var extraBusy by remember{mutableStateOf(false)}
 var pairingLink by remember(incomingInvite){mutableStateOf(incomingInvite)}
 var chatsSupported by remember{mutableStateOf(true)}
 var notice by remember{mutableStateOf<String?>(null)}
 var busy by remember{mutableStateOf(false)}
 var docs by remember{mutableStateOf(DocsView(false,emptyList(),emptyList()))}
 var chatList by remember{mutableStateOf(ChatList(false,emptyList()))}
 var openChat by remember{mutableStateOf<ChatSummary?>(null)}
 var chatMessages by remember{mutableStateOf<List<ChatMessage>>(emptyList())}
 var chatLoading by remember{mutableStateOf(false)}
 var approvalPending by remember{mutableStateOf<Pair<Approval,Boolean>?>(null)}
 var agentPending by remember{mutableStateOf<Pair<Agent,String>?>(null)}
 var taskPending by remember{mutableStateOf<WorkTask?>(null)}
 // The task whose details are open (any tab can open one), and a chat to open once the chat list has loaded.
 var openTaskId by remember{mutableStateOf<String?>(null)}
 var wantChat by remember{mutableStateOf<String?>(null)}
 suspend fun refresh(){
  try{
   val new=api.snapshot(base,token)
   val changed=snapshot.roomId.isNotBlank()&&snapshot.roomId!=new.roomId
   if(changed){openTaskId=null;wantChat=null;openChat=null;chatMessages=emptyList();chatList=ChatList(false,emptyList());reviewPage=null;approvalPending=null;agentPending=null;taskPending=null}
   snapshot=new;connected=true;live=new.mode=="live";lastSync=shortTime(java.time.Instant.now().toString())
   notice=when{!live->"Desktop did not confirm live data";changed->"The desktop changed rooms. Previous selections were closed; review the new room before acting.";else->null}
  }
  catch(e:Exception){live=false;connected=false;snapshot=snapshot.copy(agents=emptyList(),tasks=emptyList(),files=emptyList(),timeline=emptyList(),approvals=emptyList());notice="Local connection unavailable: "+(e.message?:"offline")}
 }
 /** Waits for the desktop to say what happened to a request this phone just made, and shows the answer. */
 suspend fun follow(response:String){
  val id=try{JSONObject(response).optString("requestId")}catch(_:Exception){""}
  if(id.isBlank()){notice="Request sent";return}
  repeat(20){
   delay(750)
   val found=try{api.requests(base,token).firstOrNull{it.id==id}}catch(_:Exception){null}
   if(found!=null&&found.status!="pending"){notice=(if(found.status=="done")"Done: " else "Not done: ")+found.message;refresh();return}
  }
  notice="Still waiting for the desktop to answer"
 }
 suspend fun refreshChats(){
  try{
   chatList=api.chats(base,token);chatsSupported=true
   wantChat?.let{w->chatList.chats.firstOrNull{it.id==w}?.let{chatMessages=emptyList();openChat=it;wantChat=null}}
   if(openChat==null)openChat=chatList.chats.firstOrNull{it.id=="room"}?:chatList.chats.firstOrNull()
  }
  catch(e:Exception){val m=e.message?:"";if(m.startsWith("HTTP 404")||m.startsWith("HTTP 503"))chatsSupported=false else notice="Chats unavailable: "+m.ifBlank{"offline"}}
 }
 suspend fun refreshChat(id:String){
  chatLoading=true
  try{chatMessages=api.chat(base,token,id)}catch(e:Exception){notice="Chat unavailable: "+(e.message?:"offline")}finally{chatLoading=false}
 }
 LaunchedEffect(Unit){if(saved!=null&&store.loadLanPin()!=null){refresh()}}
 LaunchedEffect(base,token){
  // Keep polling while a paired desktop is configured, so a dropped connection recovers by itself.
  while(base.isNotBlank()&&token.isNotBlank()&&api.lanFingerprint!=null){delay(8000);refresh()}
 }
 LaunchedEffect(connected){if(!connected){docs=DocsView(false,emptyList(),emptyList());chatList=ChatList(false,emptyList());chatMessages=emptyList();openChat=null}}
 LaunchedEffect(connected,tab,workView,openChat?.id,snapshot.roomId){
  if(connected&&tab==Tab.Chat){
   while(true){refreshChats();if(!chatsSupported)break;openChat?.let{refreshChat(it.id)};delay(if(openChat!=null)4000 else 6000)}
  }
 }
 LaunchedEffect(connected,tab,moreView){
  if(connected&&tab==Tab.Log){while(true){try{docs=api.docs(base,token)}catch(e:Exception){val m=e.message?:"";if(!m.startsWith("HTTP 404")&&!m.startsWith("HTTP 503"))notice="Log unavailable: "+m.ifBlank{"offline"}};delay(10000)}}
 }
 LaunchedEffect(connected,tab,workView,moreView,snapshot.roomId){
  // Read-only extras. A desktop that does not serve one (404 or 503) simply shows that screen as unavailable, without a warning.
  suspend fun <T> tryLoad(load:suspend()->T):T?=try{extraBusy=true;load()}catch(e:Exception){val m=e.message?:"";if(!m.startsWith("HTTP 404")&&!m.startsWith("HTTP 503"))notice="Could not load this screen: "+m.ifBlank{"offline"};null}finally{extraBusy=false}
  if(connected){
   if(tab==Tab.Tasks&&workView=="Reviews")reviewPage=tryLoad{api.reviews(base,token)}
   if(tab==Tab.Tasks&&(workView=="Briefing"||workView=="Projects"))briefingPage=tryLoad{api.briefing(base,token)}
   if(tab==Tab.Tasks&&workView=="Builds")buildFeed=tryLoad{api.builds(base,token)}
   if(tab==Tab.Log&&moreView=="Errors")errorsPage=tryLoad{api.errors(base,token)}
   if(tab==Tab.Settings&&moreView=="Tools")opsPage=tryLoad{api.operations(base,token)}
  }
 }
 val shownMessages=if(connected&&chatsSupported)chatMessages else emptyList()
 val chatBanner=when{!connected->"Not connected. Pair with your PC in Settings to read chats.";!chatsSupported->"This desktop does not share chats with the phone yet.";else->null}
 val displayedRoomId=snapshot.roomId
 fun destination(value:String){
  when(value){
   "Overview"->tab=Tab.Overview
   "Agents"->tab=Tab.Agents
   "Chat","Chats"->tab=Tab.Chat
   "Settings","Pairing"->{tab=Tab.Settings;moreView=if(value=="Pairing")"Pairing" else "Settings"}
   "Log","Errors","Files","History","Changelog","Handoffs"->{tab=Tab.Log;moreView=value}
   "Security","Approvals","Alerts"->{tab=Tab.Tasks;workView=if(value=="Alerts")"Alerts" else "Tasks"}
   else->{tab=Tab.Tasks;workView=value}
  }
 }
 val controlsOn=live&&snapshot.controlsAvailable
 val shownApprovals=if(live&&snapshot.approvalsAvailable)snapshot.approvals else emptyList()
 val decide:((Approval,Boolean)->Unit)?=if(live&&snapshot.approvalsAvailable)({a,ok->approvalPending=a to ok}) else null
 val pauseAll:(()->Unit)?=if(controlsOn)({agentPending=Agent("all","All shared agents","","",null,0,0,roomId=displayedRoomId) to "emergency_stop"}) else null
 fun pauseAgent(a:AgentView,action:String){agentPending=Agent(a.id,a.name,a.status,"",a.step,0,0,roomId=displayedRoomId) to action}
 fun chatWith(a:AgentView){
  val id=a.chatIndex?.let{"agent${it+1}"}?:"room"
  openTaskId=null;tab=Tab.Chat
  val found=chatList.chats.firstOrNull{it.id==id}
  if(found!=null){chatMessages=emptyList();openChat=found} else wantChat=id
 }
 val createTask:((String,String,String?,String)->Unit)?=if(controlsOn&&snapshot.tasksAvailable)({title,instructions,assignee,priority->scope.launch{
  busy=true
  try{follow(api.createTask(base,token,title,instructions,assignee,priority,snapshot.revision,deviceId,displayedRoomId))}
  catch(e:Exception){notice=e.message}
  finally{busy=false}
 }}) else null
 val navItems=Tab.entries.map{NavItem(it.title,it.icon,if(it==Tab.Tasks&&live&&snapshot.approvalsAvailable)snapshot.approvals.size else 0)}
 Box(Modifier.fillMaxSize().phaizeBackground()){
  Scaffold(containerColor=Color.Transparent,topBar={AppHeader(tab,live,connected,snapshot.host.name,lastSync,if(live&&snapshot.approvalsAvailable)snapshot.approvals.size else 0,{scope.launch{if(connected)refresh()}},{destination("Approvals")})},
   bottomBar={GlassNavBar(navItems,tab.ordinal){tab=Tab.entries[it]}}){padding->
   Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()){
    AnimatedVisibility(visible=notice!=null,enter=if(anim)fadeIn(tween(160)) else EnterTransition.None,exit=if(anim)fadeOut(tween(100)) else ExitTransition.None){
     Glass(Modifier.padding(horizontal=16.dp,vertical=4.dp)){
      Text(notice?:"",color=Pal.amber,style=MaterialTheme.typography.bodySmall)
      TextButton(onClick={notice=null}){Text("Dismiss",color=Pal.accent)}
     }
    }
    val detailTask=openTaskId?.let{id->snapshot.tasks.find{it.id==id}}
    if(openTaskId!=null) Box(Modifier.weight(1f)){
     if(detailTask!=null) TaskDetailScreen(detailTask,snapshot,shownApprovals,{openTaskId=null},decide,if(controlsOn){t->taskPending=t}else null,::chatWith)
     else Column(Modifier.padding(16.dp)){androidx.activity.compose.BackHandler{openTaskId=null};TextButton(onClick={openTaskId=null}){Text("Back")};Info("This task is no longer on your PC's list.")}
    } else
    AnimatedContent(targetState=tab,modifier=Modifier.weight(1f),transitionSpec={
     val enter=if(anim)fadeIn(tween(160)) else EnterTransition.None
     val exit=if(anim)fadeOut(tween(100)) else ExitTransition.None
     (enter togetherWith exit).using(null)
    },label="tab"){t->
     when(t){
      Tab.Overview->OverviewScreen(snapshot,connected,lastSync,controlsOn,shownApprovals,{openTaskId=it},::pauseAgent,::chatWith,pauseAll,::destination)
      Tab.Agents->AgentsBoard(snapshot,connected,controlsOn,::pauseAgent,::chatWith,{openTaskId=it},pauseAll)
      Tab.Tasks->Segments(listOf("Tasks","Reviews","Goals","Projects","Builds"),workView,{workView=it}){
       when(workView){
        "Overview"->CompanionWorkOverview(snapshot,briefingPage){destination(it)}
        "Approvals"->Approvals(snapshot,live&&snapshot.approvalsAvailable){a,ok->approvalPending=a to ok}
        "Alerts"->AlertsScreen(connected,extraBusy,alertPage,{workView="Approvals"})
        "Projects"->BriefingScreen(connected,extraBusy,briefingPage,{workView="Projects"})
        "Queue"->TasksPage(snapshot,null,queuedOnly=true)
        "Tasks"->TaskBoard(snapshot,connected,shownApprovals,decide,{openTaskId=it},createTask)
        "Briefing"->BriefingScreen(connected,extraBusy,briefingPage,{workView="Briefing"})
        "Builds"->BuildMonitorScreen(connected,extraBusy,buildFeed,{workView="Builds"})
        "Reviews"->if(live&&snapshot.controlsAvailable)CodeReviewScreen(true,extraBusy,reviewPage,{r,d->scope.launch{try{follow(api.reviewDecision(base,token,r.id,d,r.revision,deviceId,r.roomId))}catch(e:Exception){notice=e.message}};Unit})
         else ControlsOff{CodeReviewScreen(false,extraBusy,reviewPage,{_,_->})}
        "Goals"->if(live&&snapshot.controlsAvailable)key(displayedRoomId){GoalScreen(true,busy,{g,i,p->scope.launch{try{follow(api.createGoal(base,token,g,i,p,snapshot.revision,deviceId,displayedRoomId))}catch(e:Exception){notice=e.message}};Unit})}
         else ControlsOff{GoalScreen(false,false,{_,_,_->})}
        else->TasksPage(snapshot,if(live&&snapshot.controlsAvailable){task->taskPending=task} else null)
       }
      }
      Tab.Chat->ChatsPage(
       banner=chatBanner,
       chats=if(connected&&chatsSupported)chatList.chats else emptyList(),
       open=openChat,
       messages=shownMessages,
       loading=chatLoading,
       workingIds=chatList.chats.filter{it.working}.map{it.id}.toSet(),
       approvals=if(live&&snapshot.approvalsAvailable)snapshot.approvals else emptyList(),
       onApproval={a,ok->approvalPending=a to ok},
       onSend=if(live&&snapshot.controlsAvailable){c,text->scope.launch{
        val target=if(c.id=="room")"room" else snapshot.liveAgents.getOrNull((c.id.removePrefix("agent").toIntOrNull()?:0)-1)?.id
        if(target.isNullOrBlank()){notice="That agent is not available to message"}
        else try{follow(api.say(base,token,target,text,c.roomId))}catch(e:Exception){notice=e.message}
       };Unit} else null,
       onOpen={c->chatMessages=emptyList();openChat=c},
       onBack={openChat=null}
      )
      Tab.Log->Column{
       if(moreView!="Log")TextButton(onClick={moreView="Log"}){Text("Back to Log")}
       when(moreView){
        "Files"->Files(snapshot)
        "Errors"->LogCenterScreen(snapshot,connected,errorsPage,extraBusy)
        else->LogPage(snapshot,docs,{Files(it)},{History(it)})
       }
      }
      Tab.Settings->Column{
       if(moreView=="Tools")TextButton(onClick={moreView="Settings"}){Text("Back to Settings")}
       androidx.activity.compose.BackHandler(enabled=moreView=="Tools"){moreView="Settings"}
       when(moreView){
        "Settings","Pairing"->SettingsPage(prefs,pairingLink,{pairingLink=it},live,busy,{
        scope.launch{
         busy=true
         try{
          val invite=LanInvitation.parse(pairingLink)
          val bearer=api.enroll(invite)
          val state=api.snapshot(invite.base,bearer)
          require(state.mode=="live"){"Desktop did not report live monitoring"}
          store.save(invite.base,bearer,invite.fingerprint)
          base=invite.base;token=bearer;snapshot=state;connected=true;live=true;lastSync=shortTime(java.time.Instant.now().toString())
          notice="Paired over local Wi-Fi (read-only)";tab=Tab.Tasks
          pairingLink=""
         }catch(e:Exception){live=false;connected=false;notice="Pairing failed: "+(e.message?:"unknown")}
         finally{busy=false}
        }
       },{
        store.clear();api.lanFingerprint=null;token="";base="";live=false;connected=false
        snapshot=emptySnapshot();openChat=null
        notice="Phone disconnected. Revoke it on the Windows desktop to invalidate its access."
       })
        "Overview"->CompanionMore(snapshot,connected,::destination)
        "Log"->destination("Log")
        "Files"->destination("Files")
        "Errors"->destination("Errors")
        "Tools"->ControlsOff{OperationsScreen(false,extraBusy,opsPage,snapshot.agents,{moreView="Tools"},{_,_->})}
        else->CompanionMore(snapshot,connected,::destination)
       }
      }
     }
    }
   }
  }
 }
 if(taskPending!=null){
  val task=taskPending!!
  AlertDialog(onDismissRequest={taskPending=null},containerColor=Pal.panelHi,titleContentColor=Pal.text,textContentColor=Pal.muted,
   title={Text("Cancel this task?")},text={Text(task.title)},
   confirmButton={Button(onClick={taskPending=null;scope.launch{busy=true;try{follow(api.cancelTask(base,token,task.id,task.roomId))}catch(e:Exception){notice=e.message};busy=false}},enabled=!busy){Text("Cancel task")}},
   dismissButton={TextButton(onClick={taskPending=null}){Text("Keep it",color=Pal.accent)}})
 }
 if(approvalPending!=null){
  val (a,yes)=approvalPending!!
  AlertDialog(onDismissRequest={approvalPending=null},containerColor=Pal.panelHi,titleContentColor=Pal.text,textContentColor=Pal.muted,
   title={Text(if(yes)"Approve this operation once?" else "Deny this operation?")},
   text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)){Text(a.title,color=Pal.text);Info(a.resource);Info("Agent: ${a.agentId} • Risk: ${a.risk} • Revision: ${a.revision}");Text("The native desktop must re-check this request.",color=Pal.amber)}},
   confirmButton={Button(onClick={approvalPending=null;scope.launch{busy=true;try{follow(api.decide(base,token,a,yes,deviceId))}catch(e:Exception){notice=e.message};busy=false}},enabled=!busy){Text(if(yes)"Approve once" else "Deny")}},
   dismissButton={TextButton(onClick={approvalPending=null}){Text("Cancel",color=Pal.accent)}})
 }
 if(agentPending!=null){
  val (a,action)=agentPending!!
  AlertDialog(onDismissRequest={agentPending=null},containerColor=Pal.panelHi,titleContentColor=Pal.text,textContentColor=Pal.muted,
   title={Text(if(action=="emergency_stop")"Pause every agent now?" else "${action.replace('_',' ').replaceFirstChar{it.uppercase()}} ${a.name}?")},
   text={Text(if(action=="emergency_stop")"This pauses the shared room and every agent. You can resume them from here or at the PC." else "The desktop checks the request again before it does anything.")},
   confirmButton={Button(onClick={agentPending=null;scope.launch{busy=true;try{follow(api.control(base,token,a,action,snapshot.revision,deviceId))}catch(e:Exception){notice=e.message};busy=false}},enabled=!busy){Text("Confirm")}},
   dismissButton={TextButton(onClick={agentPending=null}){Text("Cancel",color=Pal.accent)}})
 }
}

@Composable private fun ListPage(content:LazyListScope.()->Unit){
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}

@Composable private fun StatCard(modifier:Modifier,value:Int?,label:String,colour:Color){
 val on=LocalAnim.current
 val shown by animateIntAsState(value?:0,motion(on,tween(800,easing=FastOutSlowInEasing)),label="count")
 Glass(modifier){
  Text(if(value==null)"—" else shown.toString(),color=colour,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
  Info(label)
 }
}

@Composable private fun AgentCard(index:Int,a:Agent,live:Boolean,onControl:(Agent,String)->Unit){
 Glass(Modifier.enter(index)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text(a.name,color=Pal.text,fontWeight=FontWeight.Bold);Tag(a.status,if(a.status=="working")Pal.green else Pal.accent)}
  Info(a.role+" • "+(a.task?:"No active task"))
  Info(if(a.metricsAvailable)"CPU ${a.cpu}%   RAM ${a.memoryMb} MB" else "Resource metrics not connected")
  if(live) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
   OutlinedButton(onClick={onControl(a,"pause")}){Text("Pause")}
   OutlinedButton(onClick={onControl(a,"resume")}){Text("Resume")}
   Button(onClick={onControl(a,"emergency_stop")},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF843637),contentColor=Color.White)){Text("Stop")}
  }
 }
}

@Composable private fun Home(s:Snapshot,go:(Tab)->Unit)=ListPage{
 if(s.mode!="live")item{Glass(Modifier.enter(0)){Text("Not paired yet",color=Pal.text,fontWeight=FontWeight.Bold);Info("Pair this phone with your PC over Wi-Fi to see your agents, files and activity.");Button(onClick={go(Tab.Settings)}){Text("Pair with your PC")}}}
 item{Glass(Modifier.enter(0)){Text(s.host.name,color=Pal.text,fontWeight=FontWeight.Bold);Info("Monitoring ${s.host.monitoring} • Containment ${s.host.containment}");Info(if(s.mode=="live")"Resource metrics not yet connected" else "Pair this phone with your PC to see live data.")}}
 item{Row(Modifier.enter(1),horizontalArrangement=Arrangement.spacedBy(10.dp)){
  StatCard(Modifier.weight(1f),s.agents.count{it.status!="idle"},"Active agents",Pal.accent)
  StatCard(Modifier.weight(1f),if(s.approvalsAvailable)s.approvals.size else null,"Approvals",Pal.amber)
 }}
 item{TextButton(onClick={go(Tab.Tasks)},modifier=Modifier.enter(2)){Text(if(s.approvalsAvailable)"Open pending approvals" else "Approvals unavailable until native integration",color=Pal.accent)}}
 itemsIndexed(s.tasks){i,t->
  val on=LocalAnim.current
  val progress by animateFloatAsState(t.progress.coerceIn(0,100)/100f,motion(on,tween(900,easing=FastOutSlowInEasing)),label="progress")
  Glass(Modifier.enter(i+3)){
   Text(t.title,color=Pal.text,fontWeight=FontWeight.Bold);Info("${t.agentId?:"Unassigned"} • ${t.status}")
   LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth(),color=Pal.accent,trackColor=Pal.accent.copy(alpha=.15f))
  }
 }
 item{if(s.mode=="live")Info("Recent recorded event sample: ${s.sampledEvents} (not full history)")}
}
@Composable private fun Agents(s:Snapshot,live:Boolean,onControl:(Agent,String)->Unit){
 var q by remember{mutableStateOf("")}
 ListPage{
  if(!live)item{Text("Native agent controls are not connected. Read-only monitoring is available.",color=Pal.amber,style=MaterialTheme.typography.bodySmall)}
  if(s.liveAgents.isNotEmpty())item{Glass(Modifier.enter(0)){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){LiveDot(s.liveAgents.any{it.working});Text("Your agents",color=Pal.text,fontWeight=FontWeight.Bold)}
   s.liveAgents.forEach{w->Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){Text(w.name,color=Pal.text,fontWeight=FontWeight.SemiBold);Info(w.step?:w.status)}
     Tag(if(w.working)"Working" else w.status,if(w.working)Pal.green else Pal.accent)
    }
    if(live&&w.id.isNotBlank())Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
     OutlinedButton(onClick={onControl(Agent(w.id,w.name,w.status,"",w.step,0,0),"pause")}){Text("Pause")}
     OutlinedButton(onClick={onControl(Agent(w.id,w.name,w.status,"",w.step,0,0),"resume")}){Text("Resume")}
    }
   }}
   if(live)Button(onClick={onControl(Agent("all","Everything","","",null,0,0),"emergency_stop")},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF843637),contentColor=Color.White)){Text("Pause everything")}
  }}
  item{OutlinedTextField(q,{q=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Find agent")},colors=fieldColors())}
  itemsIndexed(s.agents.filter{it.name.contains(q,true)||it.task?.contains(q,true)==true}){i,a->AgentCard(i,a,false,onControl)}
 }
}
@Composable private fun Approvals(s:Snapshot,live:Boolean,onDecision:(Approval,Boolean)->Unit)=ListPage{
 if(!live)item{Text("Native approvals are not connected. Remote decisions are disabled.",color=Pal.amber,style=MaterialTheme.typography.bodySmall)}
 if(live&&s.approvals.isEmpty())item{Info("No pending approvals.")}
 itemsIndexed(s.approvals){i,a->Glass(Modifier.enter(i)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text(a.title,color=Pal.text,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Tag(a.risk,if(a.risk=="critical")Pal.red else Pal.amber)}
  Info(a.detail);Text(a.resource,color=Pal.accent,style=MaterialTheme.typography.bodySmall)
  Info("${a.agentId} • ${a.type} • Expires: ${a.expiresAt}")
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={onDecision(a,false)},enabled=live,modifier=Modifier.weight(1f)){Text("Deny")}
   Button(onClick={onDecision(a,true)},enabled=live,modifier=Modifier.weight(1f)){Text("Approve once")}
  }
 }}
}
@Composable private fun Files(s:Snapshot){
 var q by remember{mutableStateOf("")}
 var filter by remember{mutableStateOf("All")}
 ListPage{
  item{OutlinedTextField(q,{q=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search path / agent")},colors=fieldColors())}
  item{Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","read","modified","created").forEach{f->FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)},
   colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Pal.accent.copy(alpha=.2f),selectedLabelColor=Pal.accent))}}}
  itemsIndexed(s.files.filter{(filter=="All"||it.action==filter)&&(it.path.contains(q,true)||it.agentId.contains(q,true))}){i,f->Glass(Modifier.enter(i)){Tag(f.action);Text(f.path,color=Pal.text,fontWeight=FontWeight.Medium);Info("${f.agentId} • ${f.timestamp} • ${f.risk}")}}
 }
}
private data class MobileLogItem(val id:String,val category:String,val title:String,val detail:String,val timestamp:String,val actor:String)

@Composable private fun History(s:Snapshot){
 var q by remember{mutableStateOf("")}
 var filter by remember{mutableStateOf("All")}
 var selected by remember{mutableStateOf<MobileLogItem?>(null)}
 val records=remember(s.timeline,s.files){
  buildList{
   s.timeline.forEach{event->
    val words=(event.type+" "+event.title+" "+event.detail).lowercase()
    val category=when{listOf("permission","approval","security","blocked","alert").any(words::contains)->"Security";listOf("task","goal","plan").any(words::contains)->"Tasks";listOf("agent","session","chat").any(words::contains)->"Agents";else->"All"}
    add(MobileLogItem(event.id,category,event.title,event.detail,event.timestamp,event.agentId?:"System"))
   }
   s.files.forEach{file->add(MobileLogItem(file.id,"Files",file.path,"${file.action} · ${file.risk}",file.timestamp,file.agentId))}
   s.events.forEach{e->add(MobileLogItem(e.id,if(e.severity=="error"||e.severity=="warning")"Security" else "Tasks",e.summary,e.taskId?.let{"Task $it"}?:"",e.at,"PhAize"))}
  }.sortedByDescending{it.timestamp}
 }
 ListPage{
  item{OutlinedTextField(q,{q=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search logs…")},colors=fieldColors())}
  item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","Security","Files","Tasks","Agents").forEach{value->FilterChip(selected=filter==value,onClick={filter=value},label={Text(value)})}}}
  val shown=records.filter{(filter=="All"||it.category==filter)&&(q.isBlank()||"${it.title} ${it.detail} ${it.actor} ${it.category}".contains(q,true))}
  if(shown.isEmpty())item{Info(if(s.mode!="live")"Connect to a desktop to see recorded activity." else "No events match this filter.")}
  itemsIndexed(shown,key={index,item->"${item.id}:$index"}){index,item->
   val words=(item.title+" "+item.detail).lowercase()
   val (icon,tint)=when{
    listOf("denied","blocked","fail","error").any(words::contains)->Icons.Outlined.Cancel to Pal.red
    listOf("complete","done","passed","approved").any(words::contains)->Icons.Outlined.CheckCircle to Pal.green
    item.category=="Security"->Icons.Outlined.Shield to Pal.amber
    item.category=="Files"->Icons.Outlined.Description to Pal.accent
    else->Icons.Outlined.Bolt to Pal.accent
   }
   Row(Modifier.enter(index).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Pal.panel).border(1.dp,Pal.border,RoundedCornerShape(14.dp)).clickable{selected=item}.padding(12.dp),
    horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(tint.copy(alpha=.13f)).border(1.dp,tint.copy(alpha=.45f),RoundedCornerShape(50)),contentAlignment=Alignment.Center){Icon(icon,null,tint=tint,modifier=Modifier.size(19.dp))}
    Column(Modifier.weight(1f)){Text(item.title,color=Pal.text,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.bodyMedium,maxLines=2);if(item.detail.isNotBlank())Text(item.detail,color=Pal.muted,style=MaterialTheme.typography.bodySmall,maxLines=1)}
    Column(horizontalAlignment=Alignment.End){Text(shortTime(item.timestamp),color=Pal.muted,style=MaterialTheme.typography.labelSmall);Text(item.actor,color=Pal.accent,style=MaterialTheme.typography.labelSmall,maxLines=1)}
   }
  }
 }
 selected?.let{item->AlertDialog(onDismissRequest={selected=null},title={Text(item.title)},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Tag(item.category);Info("${item.actor} · ${item.timestamp}");Text(item.detail,color=Pal.text)}} ,confirmButton={TextButton(onClick={selected=null}){Text("Close")}})}
}
