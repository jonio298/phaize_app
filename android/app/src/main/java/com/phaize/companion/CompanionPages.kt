package com.phaize.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val activeStates = setOf("active", "working", "running", "in_progress", "assigned", "revision")
private val attentionStates = setOf("blocked", "failed", "needs_attention", "review")
private fun stateColor(status: String) = when(status.lowercase()) {
 "completed", "active", "working", "running", "in_progress" -> Pal.green
 "blocked", "failed" -> Pal.red
 "review", "revision", "needs_attention" -> Pal.amber
 else -> Pal.muted
}
@Composable private fun PageList(content: LazyListScope.() -> Unit) {
 LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(16.dp), verticalArrangement=Arrangement.spacedBy(14.dp), content=content)
}
@Composable private fun Heading(icon: ImageVector, title: String, action: String?=null, onClick: ()->Unit={}) {
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
  Icon(icon,null,tint=Pal.accent,modifier=Modifier.size(24.dp))
  Text(title,color=Pal.text,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
  if(action!=null)TextButton(onClick=onClick){Text(action)}
 }
}
@Composable private fun Metric(modifier: Modifier, label: String, value: String, icon: ImageVector, color: Color=Pal.accent, onClick: ()->Unit={}) {
 Glass(modifier.clickable(onClick=onClick)) {
  Icon(icon,null,tint=color,modifier=Modifier.size(25.dp))
  Text(label,color=Pal.muted,style=MaterialTheme.typography.labelMedium)
  Text(value,color=color,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
 }
}
@Composable private fun Progress(value: Int) {
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
  LinearProgressIndicator(progress={value.coerceIn(0,100)/100f},modifier=Modifier.weight(1f).height(7.dp),color=Pal.accent,trackColor=Pal.accent.copy(alpha=.14f))
  Text("${value.coerceIn(0,100)}%",color=Pal.text,style=MaterialTheme.typography.labelLarge)
 }
}
@Composable private fun Destination(icon: ImageVector,title: String,detail: String,onClick: ()->Unit) {
 Glass(Modifier.clickable(onClick=onClick)) {
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
   Icon(icon,null,tint=Pal.accent,modifier=Modifier.size(30.dp))
   Column(Modifier.weight(1f)){Text(title,color=Pal.text,fontWeight=FontWeight.Bold);Info(detail)}
   Icon(Icons.Outlined.ChevronRight,null,tint=Pal.muted)
  }
 }
}
@Composable private fun Objective(s: Snapshot) {
 val task=s.tasks.firstOrNull{it.status in activeStates}?:s.tasks.firstOrNull{it.status!="completed"&&it.status!="cancelled"}
 Glass {
  Heading(Icons.Outlined.MyLocation,"Current Objective")
  Text(task?.title?:"No current objective shared",color=Pal.text)
  if(task!=null){Progress(task.progress);Info("Current desktop task · desktop stage estimate")}
  else Info("The desktop has not supplied current work.")
 }
}
@Composable private fun Events(events: List<Activity>) {
 if(events.isEmpty())Info("No recorded activity shared yet.")
 events.forEach{event->
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.padding(vertical=5.dp)) {
   Icon(Icons.Outlined.Schedule,null,tint=Pal.accent,modifier=Modifier.size(20.dp))
   Column(Modifier.weight(1f)){Text(event.title,color=Pal.text,style=MaterialTheme.typography.bodyMedium);Info("${event.agentId?:"Desktop"} · ${shortTime(event.timestamp)}");if(event.detail.isNotBlank())Info(event.detail)}
  }
  HorizontalDivider(color=Pal.border.copy(alpha=.4f))
 }
}
@Composable fun CompanionHome(s: Snapshot, connected: Boolean, synced: String, onPauseAll: (()->Unit)?, go: (String)->Unit) = PageList {
 item{Glass{Heading(Icons.Outlined.DesktopWindows,"Connected to Desktop","Details"){go("Pairing")};Text(s.host.name,color=Pal.text,fontWeight=FontWeight.SemiBold);Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){LiveDot(connected,if(connected)Pal.green else Pal.muted);Info(if(connected)"${s.host.monitoring} · ${s.host.containment}" else "Offline · last sync $synced")}}}
 item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Metric(Modifier.weight(1f),"CPU",if(connected)"${s.host.cpu}%" else "—",Icons.Outlined.Memory){go("Security")}
  Metric(Modifier.weight(1f),"RAM",if(connected)"${s.host.memoryPercent}%" else "—",Icons.Outlined.Storage){go("Security")}
 }}
 item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Metric(Modifier.weight(1f),"Active Agents",if(connected)(if(s.liveAgents.isNotEmpty())s.liveAgents.count{it.working} else s.agents.count{it.status.lowercase() in activeStates}).toString() else "—",Icons.Outlined.Groups){go("Agents")}
  Metric(Modifier.weight(1f),"Pending Approvals",if(connected&&s.approvalsAvailable)s.approvals.size.toString() else "—",Icons.Outlined.Shield,Pal.amber){go("Approvals")}
 }}
 item{Objective(s)}
 item{Glass{Heading(Icons.Outlined.Schedule,"Recent Activity","View all"){go("Log")};Events(s.timeline.takeLast(4).reversed())}}
 item{Glass{Heading(Icons.Outlined.NotificationsNone,"Priority Alerts","Open"){go("Approvals")}
  if(s.approvals.isEmpty())Info(if(s.approvalsAvailable)"No pending permissions reported." else "Permission requests are not shared.")
  s.approvals.take(3).forEach{a->TextButton(onClick={go("Approvals")}){Text(a.title,color=Pal.amber)}}
  if(connected)Info("Monitoring: ${s.host.monitoring} · Containment: ${s.host.containment}")
 }}
 item{Glass{Heading(Icons.Outlined.Bolt,"Quick Actions")
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={go("Tasks")}){Text("View Tasks")}
   OutlinedButton(onClick={go("Chat")}){Text("Agents Coop Chat")}
   OutlinedButton(onClick={onPauseAll?.invoke()},enabled=onPauseAll!=null){Text("Pause All Agents")}
  }
 }}
}

@Composable fun CompanionAgents(s: Snapshot, controls: Boolean, onControl: (Agent,String)->Unit) {
 val directory=companionDirectory(s)
 var selected by remember(s.roomId){mutableStateOf<String?>(null)}
 var filter by remember{mutableStateOf("All")}
 if(selected!=null){
  val a=directory.find{it.id==selected}
  BackHandler{selected=null}
  if(a==null)PageList{item{TextButton(onClick={selected=null}){Text("Back to agents")};Info("This session is no longer available.")}}
  else AgentDetailPage(a,s,controls&&s.liveAgents.any{it.id==a.id},{selected=null},onControl)
  return
 }
 val shown=directory.filter{when(filter){"Active"->it.status.lowercase() in activeStates;"Idle"->it.status.equals("idle",true);"Blocked"->it.status.lowercase() in attentionStates;else->true}}
 PageList{
  item{Glass{Heading(Icons.Outlined.Groups,"Agents");Info("Manage and monitor your AI agents")}}
  item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","Active","Idle","Blocked").forEach{f->FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)})}}}
  if(shown.isEmpty())item{Glass{Info("No agents in this view. Paired desktop sessions will appear here.")}}
  items(shown,key={it.id}){a->Glass(Modifier.clickable{selected=a.id}){
   Heading(Icons.Outlined.Code,a.name)
   Tag(a.status.replace('_',' '),stateColor(a.status));Info(a.role.ifBlank{"Role not shared"})
   HorizontalDivider(color=Pal.border)
   Text("Objective",fontWeight=FontWeight.SemiBold,color=Pal.text);Text(a.task?:"No current task shared",color=Pal.muted)
   s.tasks.firstOrNull{it.agentId==a.id&&it.status in activeStates}?.let{Progress(it.progress)}
   Info(if(a.metricsAvailable)"CPU ${a.cpu}%   ·   Memory ${a.memoryMb} MB" else "CPU / memory unavailable")
  }}
  item{Glass{Info("${directory.count{it.status.lowercase() in activeStates}} active · ${directory.count{it.status.equals("idle",true)}} idle · ${directory.count{it.status.lowercase() in attentionStates}} need attention")}}
 }
}
@Composable private fun AgentDetailPage(a: Agent,s: Snapshot,controls: Boolean,back: ()->Unit,onControl: (Agent,String)->Unit) {
 var section by remember(a.id){mutableStateOf("Overview")}
 Column{
  TextButton(onClick=back){Icon(Icons.Outlined.ArrowBack,null);Text("  ${a.name}")}
  Segments(listOf("Overview","Activity","Files","Controls"),section,{section=it}){
   PageList{
    when(section){
     "Activity"->item{Glass{Heading(Icons.Outlined.Schedule,"Recent Activity");Events(s.timeline.filter{it.agentId==a.id}.takeLast(30).reversed())}}
     "Files"->{
      val files=s.files.filter{it.agentId==a.id}
      if(files.isEmpty())item{Glass{Info("No file events shared for this session.")}}
      items(files,key={it.id}){f->Glass{Tag(f.action);Text(f.path,color=Pal.text);Info(shortTime(f.timestamp));Info(f.risk)}}
     }
     "Controls"->item{Glass{Heading(Icons.Outlined.Tune,"Session Controls");Info("Read: ${a.readPermission} · Write: ${a.writePermission} · Delete: ${a.deletePermission}");Info("Per-agent containment authority is not supplied by this snapshot. No containment or network changes are available here.")
      ControlButtons(a,controls,onControl)
     }}
     else->{
      item{Glass{Heading(Icons.Outlined.Code,"Current Task");Text(a.task?:"No current task",color=Pal.text);s.tasks.firstOrNull{it.agentId==a.id&&it.status in activeStates}?.let{Progress(it.progress)}}}
      item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
       Metric(Modifier.weight(1f),"CPU",if(a.metricsAvailable)"${a.cpu}%" else "—",Icons.Outlined.Memory)
       Metric(Modifier.weight(1f),"Memory",if(a.metricsAvailable)"${a.memoryMb} MB" else "—",Icons.Outlined.Layers)
      }}
      item{Glass{Heading(Icons.Outlined.Schedule,"Recent Activity");Events(s.timeline.filter{it.agentId==a.id}.takeLast(4).reversed())}}
      item{Glass{Heading(Icons.Outlined.Shield,"Session Status");Tag(a.status,stateColor(a.status));Info("Desktop containment: ${s.host.containment}");Info("Desktop monitoring: ${s.host.monitoring}");Info("Per-agent contained / adopted identity is not shared. Controls below apply to shared-room participation, not OS process termination.");ControlButtons(a,controls,onControl)}}
     }
    }
   }
  }
 }
}
@Composable private fun ControlButtons(a: Agent,enabled: Boolean,onControl: (Agent,String)->Unit) {
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  OutlinedButton(onClick={onControl(a,"pause")},enabled=enabled&&a.status!="paused"){Text("Pause")}
  OutlinedButton(onClick={onControl(a,"resume")},enabled=enabled&&a.status!="working"){Text("Resume")}
  Button(onClick={},enabled=false,colors=ButtonDefaults.buttonColors(disabledContainerColor=Pal.red.copy(alpha=.16f),disabledContentColor=Pal.red)){Text("Stop")}
 }
 if(!enabled)Info("Phone controls are unavailable. Enable and authorize them on the desktop.")
 Info("Process Stop is not supported by the current phone API.")
}

@Composable fun CompanionWorkOverview(s: Snapshot,briefing: ProjectBriefing?,go: (String)->Unit) = PageList {
 item{Objective(s)}
 item{Glass{Heading(Icons.Outlined.Layers,"Projects","View all"){go("Projects")};Text(briefing?.workspace?.takeIf{it.isNotBlank()}?:"Project portfolio not shared",color=Pal.text);Info("Open the project briefing for desktop-reported context.")}}
 item{Glass{Heading(Icons.Outlined.Checklist,"Active Tasks","View all"){go("Tasks")}
  val tasks=s.tasks.filter{it.status!="completed"&&it.status!="cancelled"}.take(4)
  if(tasks.isEmpty())Info("No active tasks shared.")
  tasks.forEach{t->TextButton(onClick={go("Tasks")}){Text(t.title)}}
 }}
 item{Glass{Heading(Icons.Outlined.Inventory2,"Reviews & Builds")
  Info("${s.tasks.count{it.status=="review"}} tasks awaiting review · Test results are not included in the task snapshot.")
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={go("Reviews")}){Text("Reviews")};OutlinedButton(onClick={go("Builds")}){Text("Builds")}}
 }}
 item{Destination(Icons.Outlined.Forum,"Shared Chat","Your coordinated workspace and agent conversations"){go("Chats")}}
 item{Destination(Icons.Outlined.AddTask,"Delegate a goal","Desktop validates scope and permissions before work starts"){go("Goals")}}
}
@Composable fun CompanionTaskDetail(t: WorkTask,s: Snapshot,back: ()->Unit,onCancel: ((WorkTask)->Unit)?) = PageList {
 item{TextButton(onClick=back){Icon(Icons.Outlined.ArrowBack,null);Text("  Task Detail")}}
 item{Glass{Heading(Icons.Outlined.Layers,t.title);Tag(t.status.replace('_',' '),stateColor(t.status))}}
 item{Glass{Heading(Icons.Outlined.Groups,"Ownership & Progress");Info("Assigned to: ${s.agents.find{it.id==t.agentId}?.name?:t.agentId?:"Unassigned"}");Info("Reviewer: not shared by desktop");Progress(t.progress);Info("Progress is the desktop's stage estimate.")}}
 item{Glass{Heading(Icons.Outlined.WarningAmber,"Blockers & Next Action");Text(t.detail?:"No task detail has been shared.",color=if(t.status in attentionStates)Pal.amber else Pal.muted)}}
 item{Glass{Heading(Icons.Outlined.Science,"Tests");Info("No task-bound native test results are supplied by this API. No pass/fail count can be verified here.")}}
 item{Glass{Heading(Icons.Outlined.Schedule,"History");Info("Task-specific transitions are not shared. Agent activity is available under Agents; it is not proof for this task.")}}
 item{Glass{Heading(Icons.Outlined.Description,"Files Affected");Info("Task-owned paths and diffs have not been shared by the desktop.")}}
 if(onCancel!=null&&t.status!="completed"&&t.status!="cancelled")item{OutlinedButton(onClick={onCancel(t)},modifier=Modifier.fillMaxWidth()){Text("Cancel task")}}
}
@Composable fun CompanionSecurity(s: Snapshot,connected: Boolean,go: (String)->Unit) = PageList {
 item{Glass{Heading(Icons.Outlined.Shield,"Protection Status");Text(if(connected)"Desktop coverage" else "Desktop offline",color=Pal.amber,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Info("Containment: ${s.host.containment}");Info("Monitoring: ${s.host.monitoring}");Info("Per-agent enforcement and collector coverage have not been shared. Overall protection cannot be verified from these summaries.")}}
 item{Destination(Icons.Outlined.HourglassEmpty,"Pending Permissions",if(s.approvalsAvailable)"${s.approvals.size} requests · inspect scope before deciding" else "Permission queue unavailable"){go("Approvals")}}
 item{Destination(Icons.Outlined.Block,"Blocked Changes",if(connected)"${s.blockedToday} reported today · open alerts for evidence" else "Unavailable while offline"){go("Alerts")}}
 item{Glass{Heading(Icons.Outlined.ViewInAr,"Containment");Info(s.host.containment.ifBlank{"Unknown"});Info("Chosen workspace and per-agent scope are not in this snapshot.")}}
 item{Glass{Heading(Icons.Outlined.MonitorHeart,"Monitoring");Info(s.host.monitoring.ifBlank{"Unknown"});Info("Open diagnostics for available collector details.")}}
 item{Button(onClick={},enabled=false,modifier=Modifier.fillMaxWidth().defaultMinSize(minHeight=64.dp),colors=ButtonDefaults.buttonColors(disabledContainerColor=Color(0xFF652B32),disabledContentColor=Color(0xFFFFCBD0))){Icon(Icons.Outlined.Stop,null);Spacer(Modifier.width(12.dp));Text("Stop All Agents",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)};Info("Unavailable: the current phone API only pauses shared-room work. It does not stop managed processes or return per-agent stop outcomes.")}
 item{Destination(Icons.Outlined.NotificationsNone,"Security Alerts","Inspect recorded alerts and timestamps"){go("Alerts")}}
}
@Composable fun CompanionMore(s: Snapshot,connected: Boolean,go: (String)->Unit) = PageList {
 item{Glass{Heading(Icons.Outlined.DesktopWindows,if(connected)"Connected to ${s.host.name}" else "No desktop connection");Info("Local Wi-Fi · paired desktop remains authoritative")}}
 item{Destination(Icons.Outlined.FolderOpen,"Files","Recent workspace file activity"){go("Files")}}
 item{Destination(Icons.Outlined.ListAlt,"Activity Logs","Events, handoffs and decisions"){go("Log")}}
 item{Destination(Icons.Outlined.AccountTree,"GitHub Builds","Configured desktop build and workflow status"){go("Builds")}}
 item{Destination(Icons.Outlined.MonitorHeart,"Diagnostics","Connection, errors and coverage details"){go("Errors")}}
 item{Destination(Icons.Outlined.Link,"Pairing","Connect or manage this phone"){go("Settings")}}
 item{Destination(Icons.Outlined.Settings,"Settings","Notifications, appearance and device connection"){go("Settings")}}
}
