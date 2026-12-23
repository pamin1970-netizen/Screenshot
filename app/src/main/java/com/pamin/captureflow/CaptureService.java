package com.pamin.captureflow;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.nio.ByteBuffer;

public class CaptureService extends Service {
    static final String START="com.pamin.captureflow.START", SHOT="com.pamin.captureflow.SHOT", STOP="com.pamin.captureflow.STOP", ADD="com.pamin.captureflow.ADD", FINISH="com.pamin.captureflow.FINISH", AUTO_STOP="com.pamin.captureflow.AUTO_STOP";
    static volatile boolean running=false;
    private static final String CHANNEL="captureflow_capture";
    private Handler main=new Handler(Looper.getMainLooper()), work;
    private HandlerThread thread;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager wm;
    private LinearLayout overlay;
    private WindowManager.LayoutParams overlayParams;
    private TextView bubble;
    private boolean expanded, busy, destroyed;
    private int density,w,h;
    private final Stitcher stitch=new Stitcher();
    private final Stitcher autoStitch=new Stitcher();
    private volatile boolean autoActive;
    private volatile int autoToken;
    private final AutoScrollPolicy autoPolicy=new AutoScrollPolicy();
    private int totalAutoFrames, autoPart, uncertainFrames;
    private long movementBeforeSwipe;
    private long autoStarted;
    private Image latest;
    @Override public void onCreate(){
        super.onCreate();
        thread=new HandlerThread("CaptureFlow frames");thread.start();work=new Handler(thread.getLooper());
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Screenshot controls",NotificationManager.IMPORTANCE_LOW));
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i==null){stopSelf();return START_NOT_STICKY;}
        String action=i.getAction();
        if(AUTO_STOP.equals(action)){finishAuto("Stopped by you");return START_NOT_STICKY;}
        if(STOP.equals(action)){if(autoActive)finishAuto("Stopped by you");else stopSelf();return START_NOT_STICKY;}
        if(SHOT.equals(action)||ADD.equals(action)){if(running)capture(action);return START_NOT_STICKY;}
        if(FINISH.equals(action)){finishStitch();return START_NOT_STICKY;}
        if(!START.equals(action)||running)return START_NOT_STICKY;
        try {
            startForeground(10,notification("Tap the floating button or notification to capture"),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            MediaProjectionManager manager=getSystemService(MediaProjectionManager.class);
            Intent data=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("data",Intent.class):i.getParcelableExtra("data");
            projection=manager.getMediaProjection(i.getIntExtra("code",Activity.RESULT_CANCELED),data);
            if(projection==null)throw new IllegalStateException("Screen permission was not granted");
            projection.registerCallback(new MediaProjection.Callback(){
                @Override public void onStop(){main.post(()->stopSelf());}
                @Override public void onCapturedContentResize(int width,int height){if(width>0&&height>0)work.post(()->resize(width,height));}
            },main);
            if(Build.VERSION.SDK_INT>=30){
                Rect bounds=wm.getMaximumWindowMetrics().getBounds(); w=bounds.width();h=bounds.height();
            }else{android.util.DisplayMetrics m=new android.util.DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(m);w=m.widthPixels;h=m.heightPixels;}
            density=getResources().getDisplayMetrics().densityDpi;
            reader=createReader(w,h);
            display=projection.createVirtualDisplay("CaptureFlow",w,h,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,work);
            running=true;
            if(Settings.canDrawOverlays(this))showOverlay();
            else toast("Use the notification controls to take screenshots");
        }catch(Exception e){toast("Could not start capture: "+e.getMessage());stopSelf();}
        return START_NOT_STICKY;
    }
    private ImageReader createReader(int width,int height){
        ImageReader r=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3);
        r.setOnImageAvailableListener(this::onFrame,work);return r;
    }
    private void resize(int width,int height){
        if(destroyed||display==null||(width==w&&height==h))return;
        try{
            ImageReader next=createReader(width,height);
            display.resize(width,height,density);
            display.setSurface(next.getSurface());
            if(latest!=null){latest.close();latest=null;}
            ImageReader prev=reader;reader=next;w=width;h=height;
            if(prev!=null)prev.close();
        }catch(Exception e){main.post(()->toast("Screen size changed. Restart capture if needed."));}
    }
    private PendingIntent command(String action,int id){
        return PendingIntent.getService(this,id,new Intent(this,CaptureService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification notification(String status){
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_capture)
            .setContentTitle(autoActive?"CaptureFlow Auto is scrolling":"CaptureFlow Auto is ready")
            .setContentText(status).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true);
        if(autoActive) builder.addAction(new Notification.Action.Builder(null,"Stop & save",command(AUTO_STOP,5)).build());
        else builder.addAction(new Notification.Action.Builder(null,"Capture",command(SHOT,2)).build())
            .addAction(new Notification.Action.Builder(null,"Add to stitch",command(ADD,3)).build())
            .addAction(new Notification.Action.Builder(null,"Stop",command(STOP,4)).build());
        return builder.build();
    }
    private void showOverlay(){
        overlay=new LinearLayout(this);overlay.setOrientation(LinearLayout.VERTICAL);overlay.setPadding(dp(5),dp(5),dp(5),dp(5));
        overlay.setBackground(MainActivity.round(0xE916363B,dp(18)));
        bubble=button("◉");bubble.setTextSize(26);bubble.setContentDescription("Capture screenshot. Long press to show controls.");
        overlay.addView(bubble,new LinearLayout.LayoutParams(dp(52),dp(52)));
        bubble.setOnClickListener(v->{if(autoActive)finishAuto("Stopped by you");else capture(SHOT);});
        bubble.setOnLongClickListener(v->{if(autoActive)finishAuto("Stopped by you");else toggleMenu();return true;});
        bubble.setOnTouchListener(new View.OnTouchListener(){
            float sx,sy;int ox,oy;boolean moved;
            public boolean onTouch(View v,android.view.MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:sx=e.getRawX();sy=e.getRawY();ox=overlayParams.x;oy=overlayParams.y;moved=false;return false;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-sx,dy=e.getRawY()-sy;
                        if(Math.abs(dx)+Math.abs(dy)>dp(9))moved=true;
                        if(moved){v.cancelLongPress();overlayParams.x=(int)(ox+dx);overlayParams.y=(int)(oy+dy);wm.updateViewLayout(overlay,overlayParams);return true;}return false;
                    case MotionEvent.ACTION_UP:if(moved){v.setPressed(false);return true;}return false;
                    default:return false;
                }
            }
        });
        overlayParams=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        overlayParams.gravity=Gravity.TOP|Gravity.LEFT;overlayParams.x=dp(12);overlayParams.y=dp(145);
        wm.addView(overlay,overlayParams);
    }
    private TextView button(String label){
        TextView t=new TextView(this);t.setText(label);t.setTextColor(Color.WHITE);t.setGravity(Gravity.CENTER);t.setTextSize(14);
        t.setPadding(dp(10),dp(10),dp(10),dp(10));t.setBackground(MainActivity.round(0xFF166C68,dp(12)));return t;
    }
    private void toggleMenu(){
        if(overlay==null)return;
        if(expanded){overlay.removeViews(1,overlay.getChildCount()-1);expanded=false;return;}
        expanded=true;
        addControl("Auto scroll to end",this::startAuto);
        addControl("Add scroll frame",()->capture(ADD));
        addControl("Save long image",this::finishStitch);
        addControl("Discard stitch",()->work.post(()->{stitch.reset();main.post(()->toast("Stitch discarded"));}));
        addControl("Stop capture",this::stopSelf);
    }
    private void addControl(String label,Runnable r){
        TextView t=button(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(5);overlay.addView(t,p);t.setOnClickListener(v->r.run());
    }
    private void capture(String kind){
        if(busy||autoActive||!running)return;
        busy=true;
        if(overlay!=null)overlay.setVisibility(View.INVISIBLE);
        // Hide the overlay before reading the latest compositor frame.
        main.postDelayed(()->{if(!destroyed)work.post(()->captureLatest(kind));},overlay==null?1800:500);
    }
    private void onFrame(ImageReader source){
        try{
            Image image=source.acquireLatestImage();
            if(image==null)return;
            if(destroyed||source!=reader){image.close();return;}
            if(latest!=null)latest.close();
            latest=image;
        }catch(IllegalStateException ignored){}
    }
    private Bitmap frameBitmap(){
        if(latest==null)throw new IllegalStateException("No screen frame");
        Image.Plane plane=latest.getPlanes()[0];ByteBuffer bytes=plane.getBuffer().duplicate();bytes.rewind();
        int width=latest.getWidth(),height=latest.getHeight();
        Bitmap frame=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        int[] pixels=new int[width];
        try{
            for(int y=0;y<height;y++){
                int base=y*plane.getRowStride();
                for(int x=0;x<width;x++){
                    int p=base+x*plane.getPixelStride();
                    pixels[x]=Color.argb(255,bytes.get(p)&255,bytes.get(p+1)&255,bytes.get(p+2)&255);
                }
                frame.setPixels(pixels,0,width,0,y,width,1);
            }
            return frame;
        }catch(Exception ex){frame.recycle();throw ex;}
    }
    private void captureLatest(String kind){
        if(destroyed)return;
        try{
            Bitmap frame=frameBitmap();String message;
            try{
                if(ADD.equals(kind))message=stitch.add(frame);
                else{Shots.save(this,frame,"Screen");message="Screenshot saved to Pictures/CaptureFlow";}
            }finally{frame.recycle();}
            complete(message);
        }catch(Exception|OutOfMemoryError e){complete(latest==null?"No screen frame received. Try again.":"Capture failed. Try again or reduce screen size.");}
    }

    // Auto scrolling is opt-in, limited to the current capture session and requires
    // an enabled gesture-only accessibility service. Screen images stay local.
    private void startAuto(){
        if(!running||busy||autoActive)return;
        if(!ScrollAssist.ready()){toast("First enable CaptureFlow Auto Scroll in Accessibility settings.");return;}
        if(expanded)toggleMenu();
        autoActive=true;busy=true;autoToken++;final int token=autoToken;
        autoPolicy.reset();totalAutoFrames=0;autoPart=0;uncertainFrames=0;movementBeforeSwipe=ScrollAssist.movementSerial();autoStarted=SystemClock.elapsedRealtime();
        if(bubble!=null){bubble.setText("■");bubble.setContentDescription("Stop automatic scrolling and save");}
        if(overlay!=null)overlay.setVisibility(View.INVISIBLE);
        updateNotification("Automatic scroll starting. Tap Stop & save to finish early.");
        work.post(()->{autoStitch.reset();main.postDelayed(()->readAutoFrame(token,0),650);});
    }
    private boolean validAuto(int token){return autoActive&&!destroyed&&token==autoToken;}
    private void readAutoFrame(int token,int attempt){readAutoFrame(token,attempt,false);}
    private void readAutoFrame(int token,int attempt,boolean append){
        if(!validAuto(token))return;
        final boolean moved=ScrollAssist.movementSerial()!=movementBeforeSwipe;
        work.post(()->{
            if(!validAuto(token))return;
            if(latest==null&&attempt<3){main.postDelayed(()->readAutoFrame(token,attempt+1,append),400);return;}
            Bitmap frame=null;
            try{
                frame=frameBitmap();
                if(!validAuto(token))return;
                Stitcher.Result result=autoStitch.addFrame(frame,true,append);
                if(result==Stitcher.Result.LIMIT){
                    // Split very long pages into multiple PNGs instead of ending early.
                    Shots.save(this,autoStitch.combined,"AutoLong_Part"+(++autoPart));
                    autoStitch.reset();
                    result=autoStitch.addFrame(frame,true,false);
                }
                final Stitcher.Result observed=result;
                final int frames=autoStitch.count;
                main.post(()->onAutoResult(token,observed,frames,moved,append));
            }catch(Exception|OutOfMemoryError e){main.post(()->{if(validAuto(token))finishAuto("Capture error — saved available frames");});}
            finally{if(frame!=null)frame.recycle();}
        });
    }
    private void onAutoResult(int token,Stitcher.Result result,int frames,boolean moved,boolean appended){
        if(!validAuto(token))return;
        android.util.Log.i("CaptureFlowAuto","frame="+result+" moved="+moved+" total="+totalAutoFrames+" fallback="+appended);
        AutoScrollPolicy.Action action;
        if(result==Stitcher.Result.ADDED){
            totalAutoFrames++;
            if(appended)uncertainFrames++;
            action=autoPolicy.observe(AutoScrollPolicy.Observation.ADVANCED,moved);
        }else if(result==Stitcher.Result.SAME)action=autoPolicy.observe(AutoScrollPolicy.Observation.UNCHANGED,moved);
        else if(result==Stitcher.Result.NO_MATCH)action=autoPolicy.observe(AutoScrollPolicy.Observation.UNMATCHED,moved);
        else {finishAuto(result==Stitcher.Result.SIZE_CHANGED?"Screen size changed — saved partial image":"Image size limit reached — saved partial image");return;}
        if(action==AutoScrollPolicy.Action.FINISH){finishAuto("End of scroll detected");return;}
        if(action==AutoScrollPolicy.Action.RETRY_FRAME){main.postDelayed(()->readAutoFrame(token,0),900);return;}
        if(action==AutoScrollPolicy.Action.APPEND_FRAME){main.postDelayed(()->readAutoFrame(token,0,true),300);return;}
        if(totalAutoFrames>=180||SystemClock.elapsedRealtime()-autoStarted>720000){
            finishAuto("Capture safety limit reached — saved available frames");return;
        }
        if(overlay!=null)overlay.setVisibility(View.VISIBLE);
        updateNotification("Captured "+totalAutoFrames+" frames. Tap Stop & save anytime.");
        main.postDelayed(()->performAutoSwipe(token),500);
    }
    private void performAutoSwipe(int token){
        if(!validAuto(token))return;
        if(overlay!=null)overlay.setVisibility(View.INVISIBLE);
        main.postDelayed(()->{
            if(!validAuto(token))return;
            movementBeforeSwipe=ScrollAssist.movementSerial();
            ScrollAssist.swipe(autoPolicy.lane(),ok->main.post(()->{
                if(!validAuto(token))return;
                if(!ok){
                    if(autoPolicy.swipeFailed()){finishAuto("Scroll was interrupted — saved available frames");return;}
                    main.postDelayed(()->performAutoSwipe(token),650);return;
                }
                autoPolicy.swipeSucceeded();
                main.postDelayed(()->readAutoFrame(token,0),1100);
            }));
        },260);
    }
    private void finishAuto(String reason){
        if(!autoActive)return;
        autoActive=false;autoToken++;
        if(bubble!=null){bubble.setText("◉");bubble.setContentDescription("Capture screenshot. Long press to show controls.");}
        if(overlay!=null)overlay.setVisibility(View.VISIBLE);
        work.post(()->{
            int frames=autoStitch.count;
            String message;
            try{
                if(autoStitch.combined!=null){
                    Shots.save(this,autoStitch.combined,autoPart>0?"AutoLong_Part"+(++autoPart):"AutoLong");
                    message=reason+". "+totalAutoFrames+" frames saved"+(autoPart>0?" in "+autoPart+" parts":"")+(uncertainFrames>0?"; "+uncertainFrames+" uncertain joins may repeat content":"")+".";
                    android.util.Log.i("CaptureFlowAuto","AUTO_FINISHED reason="+reason+" frames="+totalAutoFrames+" uncertain="+uncertainFrames);
                }else message=reason+". No image captured.";
            }catch(Exception|OutOfMemoryError e){message="Could not save automatically captured image.";}
            finally{autoStitch.reset();}
            final String result=message;
            main.post(()->{if(destroyed)return;busy=false;toast(result);updateNotification(result);});
        });
    }
    private void updateNotification(String message){
        try{getSystemService(NotificationManager.class).notify(10,notification(message));}catch(SecurityException ignored){}
    }
    private void complete(String message){main.post(()->{if(destroyed)return;busy=false;if(overlay!=null)overlay.setVisibility(View.VISIBLE);toast(message);
        updateNotification(message);});}
    private void finishStitch(){
        if(!running)return;
        work.post(()->{if(stitch.combined==null){main.post(()->toast("Add at least one scroll frame first"));return;}
            try{Shots.save(this,stitch.combined,"Long");stitch.reset();main.post(()->toast("Long screenshot saved"));}
            catch(Exception e){main.post(()->toast("Could not save the long screenshot"));}});
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override public void onDestroy(){
        destroyed=true;running=false;autoActive=false;autoToken++;
        if(overlay!=null){try{wm.removeView(overlay);}catch(Exception ignored){}overlay=null;}
        if(display!=null){display.release();display=null;}
        if(work!=null)work.post(()->{if(latest!=null){latest.close();latest=null;}if(reader!=null){reader.close();reader=null;}stitch.reset();autoStitch.reset();});
        if(projection!=null){projection.stop();projection=null;}
        if(thread!=null)thread.quitSafely();
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
