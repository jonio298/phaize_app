package com.phaize.companion

import org.junit.Assert.*
import org.junit.Test

class CompanionDirectoryTest {
 @Test fun same_display_name_never_merges_session_authority_or_metrics() {
  val s=Snapshot(1,"live",Host("PC",true,"unknown","unknown",0,0),
   listOf(Agent("monitor","Codex","active","",null,42,600,true)),emptyList(),emptyList(),emptyList(),emptyList(),0,0,0,false,true,true,0,
   listOf(LiveAgent("opaque-room-id","Codex","Working",true,"Writing")),"room-a")
  val directory=companionDirectory(s)
  assertEquals(2,directory.size)
  assertEquals("opaque-room-id",directory[0].id)
  assertEquals("room-a",directory[0].roomId)
  assertFalse(directory[0].metricsAvailable)
  assertEquals("monitor",directory[1].id)
  assertTrue(directory[1].metricsAvailable)
 }
 @Test fun an_exact_duplicate_id_is_shown_once_using_current_room_state() {
  val s=Snapshot(1,"live",Host("PC",true,"unknown","unknown",0,0),
   listOf(Agent("a","Old label","active","",null,0,0)),emptyList(),emptyList(),emptyList(),emptyList(),0,0,0,false,true,true,0,
   listOf(LiveAgent("a","New label","Idle",false,null)),"room-b")
  assertEquals(1,companionDirectory(s).size)
  assertEquals("New label",companionDirectory(s).single().name)
  assertEquals("room-b",companionDirectory(s).single().roomId)
 }
}
