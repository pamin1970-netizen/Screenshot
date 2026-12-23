package com.pamin.captureflow;

import android.graphics.*;

final class Stitcher {
    static final long MAX_PIXELS=18000000L;
    static final int MAX_HEIGHT=24000;
    Bitmap combined;
    Bitmap last;
    int count;
    String add(Bitmap frame) {
        final int width=frame.getWidth(), height=frame.getHeight();
        // Keep normal screen edges except a small status/navigation region.
        int trim=Math.max(0,Math.round(height*.035f));
        Bitmap page=Bitmap.createBitmap(frame,0,trim,width,height-2*trim);
        if(combined==null) {
            combined=page.copy(Bitmap.Config.ARGB_8888,false); last=page; count=1; return "Frame 1 added";
        }
        if(last.getWidth()!=page.getWidth() || last.getHeight()!=page.getHeight()) {
            page.recycle(); return "Screen size changed — finish this stitch first";
        }
        int overlap=overlap(last,page);
        if(overlap>=page.getHeight()-8){page.recycle(); return "No scroll detected. Scroll, then add another frame.";}
        int extra=page.getHeight()-overlap;
        int total=combined.getHeight()+extra;
        if(total>MAX_HEIGHT || (long)total*width>MAX_PIXELS){page.recycle();return "Image limit reached — finish and save";}
        Bitmap next=Bitmap.createBitmap(width,total,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(next);
        canvas.drawBitmap(combined,0,0,null);
        canvas.drawBitmap(page,new Rect(0,overlap,width,page.getHeight()),new Rect(0,combined.getHeight(),width,total),null);
        combined.recycle(); last.recycle(); combined=next; last=page; count++;
        return "Frame "+count+" added"+(overlap==0?" (no overlap found)":"");
    }
    // Match the bottom of the previous frame to the top of the new frame.
    // Coarse-to-fine sampled RGB differences avoid full-frame comparisons.
    private static int overlap(Bitmap a,Bitmap b){
        int h=a.getHeight(),w=a.getWidth();
        int best=0; double bestScore=Double.MAX_VALUE;
        for(int k=h;k>=Math.max(45,h/12);k-=6){
            double score=score(a,b,k,w,h);
            if(score<bestScore){bestScore=score;best=k;}
        }
        int coarse=best;
        for(int k=Math.min(h,coarse+6);k>=Math.max(45,coarse-6);k--){
            double score=score(a,b,k,w,h);
            if(score<bestScore){bestScore=score;best=k;}
        }
        return bestScore<12.0?best:0;
    }
    private static double score(Bitmap a,Bitmap b,int overlap,int w,int h){
        long sum=0,n=0;
        for(int r=1;r<=18;r++){
            int y=Math.min(overlap-1,(int)((long)r*overlap/19));
            for(int j=1;j<=14;j++){
                int x=j*w/15;
                int p=a.getPixel(x,h-overlap+y),q=b.getPixel(x,y);
                sum+=Math.abs(Color.red(p)-Color.red(q))+Math.abs(Color.green(p)-Color.green(q))+Math.abs(Color.blue(p)-Color.blue(q));n+=3;
            }
        }
        // Penalize very short guesses slightly.
        return (double)sum/n+2.0*(1-(double)overlap/h);
    }
    void reset(){if(combined!=null)combined.recycle();if(last!=null)last.recycle();combined=null;last=null;count=0;}
}
