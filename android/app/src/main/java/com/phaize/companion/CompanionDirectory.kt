package com.phaize.companion

/** A room member's opaque id is distinct from a monitored OS session. Names
 * never authorize a control or merge resource metrics from another session. */
fun companionDirectory(s: Snapshot): List<Agent> {
 val room=s.liveAgents.map { Agent(it.id,it.name,if(it.working)"working" else it.status.lowercase(),"Shared room",it.step,0,0,roomId=s.roomId) }
 val ids=room.map{it.id}.toSet()
 return room+s.agents.filter{it.id !in ids}.map{it.copy(role=it.role.ifBlank{"Monitored session"})}
}
