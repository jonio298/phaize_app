package com.phaize.companion

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Tests real model parsing and request serialization; transport is local memory, not a TLS test. */
class RoomContextTest {
 private class Reply(url:URL,val body:String,val code:Int=200):HttpsURLConnection(url){
  val sent=ByteArrayOutputStream()
  override fun getOutputStream()=sent
  override fun getInputStream()=ByteArrayInputStream(body.toByteArray())
  override fun getErrorStream()=ByteArrayInputStream(body.toByteArray())
  override fun getResponseCode()=code
  override fun connect(){}
  override fun disconnect(){}
  override fun usingProxy()=false
  override fun getCipherSuite()="test"
  override fun getLocalCertificates():Array<Certificate>?=null
  override fun getServerCertificates():Array<Certificate> = emptyArray()
  fun payload()=JSONObject(sent.toString("UTF-8"))
 }
 private class Transport(var body:String="{}",var code:Int=200){
  val calls=mutableListOf<Reply>()
  val api=ApiClient{url->Reply(url,body,code).also{calls.add(it)}}.also{it.lanFingerprint="0".repeat(64)}
 }
 private val base="https://192.168.1.2:8791"
 private fun snapshot(room:String?)=JSONObject().apply{
  put("mode","live");put("revision",1);put("host",JSONObject().put("name","PC"))
  if(room!=null)put("roomId",room)
  put("controlsAvailability","connected");put("approvalsAvailability","connected")
  put("agents",org.json.JSONArray().put(JSONObject().put("id","a1").put("name","Codex")))
  put("tasks",org.json.JSONArray().put(JSONObject().put("id","t1").put("title","Fix it")))
  put("approvals",org.json.JSONArray().put(JSONObject().put("id","ap1").put("revision",1)))
 }.toString()
 @Test fun cachedTaskKeepsItsRoomAfterAnotherRoomIsPolled()=runBlocking{
  val t=Transport(snapshot("room-a"));val old=t.api.snapshot(base,"token").tasks.single()
  t.body=snapshot("room-b");assertEquals("room-b",t.api.snapshot(base,"token").roomId)
  t.body="{}";t.api.cancelTask(base,"token",old.id,old.roomId)
  assertEquals("/v2/tasks/t1/cancel",t.calls.last().url.path)
  assertEquals("room-a",t.calls.last().payload().getString("roomId"))
 }
 @Test fun approvalAndAgentSelectionsRetainTheirDisplayedRoom()=runBlocking{
  val state=parseSnapshot(snapshot("room-a"));val t=Transport()
  t.api.decide(base,"token",state.approvals.single(),true,"phone")
  assertEquals("room-a",t.calls.last().payload().getString("roomId"))
  assertEquals("approve_once",t.calls.last().payload().getString("decision"))
  t.api.control(base,"token",state.agents.single(),"pause",1,"phone")
  assertEquals("/v2/agents/a1/control",t.calls.last().url.path)
  assertEquals("room-a",t.calls.last().payload().getString("roomId"))
 }
 @Test fun reviewAndChatModelsRetainTheirOwnRoom()=runBlocking{
  val reviews=parseReviewPage("{\"roomId\":\"room-a\",\"reviews\":[{\"id\":\"t1\"}]}")
  val chats=parseChatList("{\"roomId\":\"room-a\",\"availability\":\"connected\",\"chats\":[{\"id\":\"room\"}]}")
  val t=Transport();val review=reviews.reviews.single();val chat=chats.chats.single()
  t.api.reviewDecision(base,"token",review.id,"approve_review",review.revision,"phone",review.roomId)
  t.api.say(base,"token",chat.id,"hello",chat.roomId)
  assertTrue(t.calls.all{it.url.path.startsWith("/v2/")&&it.payload().getString("roomId")=="room-a"})
 }
 @Test fun missingLanRoomFailsBeforeOpeningAConnection(){
  val t=Transport();val error=runCatching{runBlocking{t.api.cancelTask(base,"token","t1")}}.exceptionOrNull()
  assertTrue(error is IllegalArgumentException);assertTrue(t.calls.isEmpty())
 }
 @Test fun oldDesktopRejectsTheV2RouteWithoutAV1Fallback(){
  val t=Transport("{}",404)
  val error=runCatching{runBlocking{t.api.cancelTask(base,"token","t1","room-a")}}.exceptionOrNull()
  assertTrue(error is IllegalStateException);assertTrue(error?.message.orEmpty().contains("Update the desktop"))
  assertEquals(1,t.calls.size);assertEquals("/v2/tasks/t1/cancel",t.calls.single().url.path)
 }
 @Test fun olderLanSnapshotsNeverOfferControls()=runBlocking{
  val t=Transport(snapshot(null));val state=t.api.snapshot(base,"token")
  assertFalse(state.controlsAvailable);assertFalse(state.approvalsAvailable)
  assertEquals("/v1/snapshot",t.calls.single().url.path)
 }
 @Test fun nonLanGatewayRetainsItsExistingV1Contract()=runBlocking{
  val t=Transport();t.api.lanFingerprint=null;t.api.cancelTask(base,"token","t1")
  assertEquals("/v1/tasks/t1/cancel",t.calls.single().url.path);assertFalse(t.calls.single().payload().has("roomId"))
 }
}
