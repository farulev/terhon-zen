package com.phoneuse.ui.voice

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import kotlinx.coroutines.*

/** User-started, visible experimental acoustic bridge. No call audio interception or auto-dial. */
class CallOverlayService:Service(){
    private val ui=Handler(Looper.getMainLooper())
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var window:WindowManager?=null
    private var panel:LinearLayout?=null
    private var status:TextView?=null
    private var autoAttempted=false
    private var textMode=false
    private var speakerWasOff=false
    private var session:NativeVoiceSession?=null
    private var observation:Job?=null
    private var deadline=0L
    private var opened=0L
    private var sawCall=false
    private var purpose=""
    private val audio by lazy{getSystemService(AudioManager::class.java)}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun inCall()=audio.mode==AudioManager.MODE_IN_CALL
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        @Suppress("DEPRECATION")
        val ready=intent?.getParcelableExtra<android.os.ResultReceiver>("ready")
        if(panel!=null){ready?.send(0,null);return START_NOT_STICKY}
        if(!Settings.canDrawOverlays(this)){ready?.send(0,null);stopSelf();return START_NOT_STICKY}
        purpose=intent?.getStringExtra("purpose")?.take(1000).orEmpty()
        textMode=intent?.getBooleanExtra("textMode",false)==true
        try{
            val nm=getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("call_overlay","Terhon call overlay",NotificationManager.IMPORTANCE_LOW))
            val stop=PendingIntent.getService(this,94,Intent(this,CallOverlayService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val note=Notification.Builder(this,"call_overlay")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Terhon call overlay")
                .setContentText("Experimental. Stop at any time.").setOngoing(true)
                .addAction(Notification.Action.Builder(null,"Close",stop).build()).build()
            startForeground(9401,note,if(textMode)ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            showPanel()
            opened=SystemClock.elapsedRealtime()
            if(textMode){observation=scope.launch{SamsungTextCallSession(applicationContext,purpose){status?.text=it}.run()}}else ui.post(tick)
            ready?.send(1,null)
        }catch(_:Exception){ready?.send(0,null);stopSelf()}
        return START_NOT_STICKY
    }
    private fun showPanel(){
        val wm=getSystemService(WindowManager::class.java)
        window=wm
        val root=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(dp(12),dp(8),dp(12),dp(8))
            background=GradientDrawable().apply{setColor(Color.rgb(18,18,18));cornerRadius=dp(18).toFloat();setStroke(dp(1),Color.DKGRAY)}
        }
        fun label(s:String)=TextView(this).apply{text=s;setTextColor(Color.WHITE);textSize=13f}
        root.addView(label("Terhon • Call test").apply{setTextColor(Color.rgb(246,153,21));textSize=15f})
        status=label("Waiting for a phone call. Microphone off.")
        root.addView(status)
        root.addView(Button(this).apply{text="Close overlay";setOnClickListener{stopSelf()}},LinearLayout.LayoutParams(-1,-2))
        val params=WindowManager.LayoutParams(dp(240),-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT)
        params.gravity=Gravity.TOP or Gravity.END
        params.x=dp(8);params.y=dp(110)
        wm.addView(root,params);panel=root
    }
    private fun begin(){
        if(autoAttempted||session!=null||!inCall())return
        autoAttempted=true
        sawCall=true
        deadline=SystemClock.elapsedRealtime()+120000
        status?.text="Connecting voice…"
        val call=NativeVoiceSession(applicationContext,"chat",callTest=true,callPurpose=purpose)
        session=call
        observation=scope.launch{
            call.state.collect{
                status?.text=it.phase
                if(it.phase !in setOf("Connecting","Reconnecting","Listening","Speaking","Processing speech")){
                    call.stop()
                    session=null
                    status?.text="AI session ended. Close overlay to retry."
                    cancel()
                }
            }
        }
        scope.launch(Dispatchers.IO){call.connect("auto")}
    }
    private val tick=object:Runnable{
        override fun run(){
            val now=SystemClock.elapsedRealtime()
            if(now-opened>300000 || (session!=null&&now>=deadline) || (sawCall&&!inCall())){stopSelf();return}
            if(inCall()){
                if(!sawCall&&session==null)status?.text="After answer, turn on speakerphone. AI starts automatically."
                sawCall=true
                if(!audio.isSpeakerphoneOn)speakerWasOff=true
                if(speakerWasOff&&audio.isSpeakerphoneOn&&!autoAttempted)begin()
            }else{
            }
            ui.postDelayed(this,500)
        }
    }
    override fun onDestroy(){
        ui.removeCallbacks(tick)
        observation?.cancel()
        session?.stop()
        session=null
        scope.cancel()
        panel?.let{runCatching{window?.removeView(it)}}
        panel=null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
