package com.pamin.captureflow;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import java.util.function.Consumer;

/** Gesture-only accessibility service. It does not request access to the view hierarchy. */
public final class ScrollAssist extends AccessibilityService {
    private static volatile ScrollAssist connected;
    // Numeric scroll metadata only; no accessibility text or node inspection.
    private static volatile long movementSerial;
    private int lastWindow=-1,lastY=-1,lastIndex=-1;
    static long movementSerial(){return movementSerial;}
    public static boolean ready(){return connected!=null;}
    @Override protected void onServiceConnected(){super.onServiceConnected();connected=this;}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(event.getEventType()!=AccessibilityEvent.TYPE_VIEW_SCROLLED)return;
        int win=event.getWindowId(),y=event.getScrollY(),index=event.getFromIndex();
        boolean moved=event.getScrollDeltaY()>0||(win==lastWindow&&((y>=0&&lastY>=0&&y>lastY)||(index>=0&&lastIndex>=0&&index>lastIndex)));
        if(moved)movementSerial++;
        lastWindow=win;lastY=y;lastIndex=index;
    }
    @Override public void onInterrupt(){}
    @Override public boolean onUnbind(android.content.Intent intent){if(connected==this)connected=null;return super.onUnbind(intent);}
    @Override public void onDestroy(){if(connected==this)connected=null;super.onDestroy();}

    static void swipe(int lane,Consumer<Boolean> done){
        ScrollAssist service=connected;
        if(service==null){done.accept(false);return;}
        try{
            DisplayMetrics metrics=new DisplayMetrics();
            WindowManager wm=service.getSystemService(WindowManager.class);
            wm.getDefaultDisplay().getRealMetrics(metrics);
            float[] xs={.50f,.35f,.65f,.50f};
            float x=metrics.widthPixels*xs[Math.floorMod(lane,xs.length)];
            float start=metrics.heightPixels*.76f,end=metrics.heightPixels*(lane==3?.25f:.40f);
            Path path=new Path();path.moveTo(x,start);path.lineTo(x,end);
            GestureDescription gesture=new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path,0,650)).build();
            boolean accepted=service.dispatchGesture(gesture,new GestureResultCallback(){
                @Override public void onCompleted(GestureDescription gesture){done.accept(true);}
                @Override public void onCancelled(GestureDescription gesture){done.accept(false);}
            },new Handler(Looper.getMainLooper()));
            if(!accepted)done.accept(false);
        }catch(Exception ex){done.accept(false);}
    }
}
