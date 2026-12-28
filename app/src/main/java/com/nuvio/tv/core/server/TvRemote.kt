package com.nuvio.tv.core.server

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import fi.iki.elonen.NanoHTTPD
import java.util.UUID

/** Explicit, temporary LAN remote for the app window. No text entry, URLs or shell commands. */
class TvRemote(private val activity: Activity, private val address: String) : NanoHTTPD(address, 0) {
    private val token = UUID.randomUUID().toString()
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var active = true
    val url get() = "http://$address:$listeningPort/#$token"
    private val commands = mapOf("up" to KeyEvent.KEYCODE_DPAD_UP, "down" to KeyEvent.KEYCODE_DPAD_DOWN,
        "left" to KeyEvent.KEYCODE_DPAD_LEFT, "right" to KeyEvent.KEYCODE_DPAD_RIGHT,
        "ok" to KeyEvent.KEYCODE_DPAD_CENTER, "back" to KeyEvent.KEYCODE_BACK,
        "play" to KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "menu" to KeyEvent.KEYCODE_MENU)

    fun begin() {
        start(3000, true)
        handler.postDelayed({ (activity as? com.nuvio.tv.MainActivity)?.stopRemote() ?: end() }, 15 * 60_000L)
    }

    fun end() {
        active = false
        handler.removeCallbacksAndMessages(null)
        stop()
    }

    override fun serve(session: IHTTPSession): Response {
        if (active && session.method == Method.GET && session.uri == "/") {
            return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", PAGE).apply {
                addHeader("Cache-Control", "no-store")
                addHeader("X-Frame-Options", "DENY")
                addHeader("Referrer-Policy", "no-referrer")
            }
        }
        val code = commands[session.uri.removePrefix("/")]
        if (!active || code == null || session.method != Method.POST ||
            session.headers["x-tv"] != token || session.headers["host"] != "$address:$listeningPort") {
            return newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Unavailable")
        }
        handler.post {
            if (active && activity.hasWindowFocus() && !activity.isFinishing) {
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
        }
        return newFixedLengthResponse("OK")
    }

    private companion object {
        const val PAGE = """<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
<title>NuvCloudTV</title><style>body{background:#09121f;color:white;font:17px system-ui;text-align:center;margin:10vh auto;max-width:420px}
main{display:grid;grid-template-columns:repeat(3,1fr);gap:9px;padding:12px}button{height:78px;background:#1d324b;border:none;border-radius:20px;color:white;font-size:23px;touch-action:manipulation}button:active,#ok{background:#77dcff;color:#09121f}</style>
<h2>NuvCloudTV</h2><main><i></i><button id="up">▲</button><i></i>
<button id="left">◀</button><button id="ok">OK</button><button id="right">▶</button><i></i>
<button id="down">▼</button><i></i><button id="back">↩</button><button id="play">▶Ⅱ</button><button id="menu">☰</button></main>
<p></p><script>const token=location.hash.slice(1);history.replaceState(null,'','/');
document.querySelectorAll('button').forEach(b=>b.onclick=async()=>{try{
const r=await fetch('/'+b.id,{method:'POST',headers:{'X-TV':token}});
if(!r.ok)throw Error();document.querySelector('p').textContent=''
}catch(e){document.querySelector('p').textContent='Scan QR again'}})</script>"""
    }
}
