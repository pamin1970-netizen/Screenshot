package com.pamin.captureflow;
import android.graphics.*;

final class Stitcher {
    static final long MAX_PIXELS=14000000L;
    static final int MAX_HEIGHT=32000;
    enum Result { ADDED, SAME, NO_MATCH, SIZE_CHANGED, LIMIT }
    Bitmap combined, last;
    int count, logicalHeight;
    private int[] previousSamples;
    private int[] samples(Bitmap page){
        int h=page.getHeight(),w=page.getWidth(),cols=ScrollMatcher.COLS;
        int[] data=new int[h*cols];
        for(int y=0;y<h;y++)for(int x=0;x<cols;x++)data[y*cols+x]=page.getPixel((2*x+1)*w/(2*cols),y);
        return data;
    }
    String add(Bitmap frame){
        Result result=addFrame(frame,false);
        switch(result){
            case ADDED:return "Frame "+count+" added";
            case SAME:return "No scroll detected. Scroll, then add another frame.";
            case SIZE_CHANGED:return "Screen size changed — save this stitch first";
            case LIMIT:return "Image limit reached — save the long image";
            default:return "No matching overlap";
        }
    }
    Result addFrame(Bitmap frame,boolean strict){return addFrame(frame,strict,false);}
    Result addFrame(Bitmap frame,boolean strict,boolean forceAppend){
        int width=frame.getWidth(),height=frame.getHeight();
        int trim=Math.max(1,Math.round(height*.035f));
        Bitmap page=Bitmap.createBitmap(frame,0,trim,width,height-2*trim);
        try{
            int[] nextSamples=samples(page);
            if(last==null){
                combined=page.copy(Bitmap.Config.ARGB_8888,false);
                last=page;logicalHeight=page.getHeight();previousSamples=nextSamples;count=1;return Result.ADDED;
            }
            if(last.getWidth()!=page.getWidth()||last.getHeight()!=page.getHeight())return Result.SIZE_CHANGED;
            int shift=forceAppend?page.getHeight():ScrollMatcher.displacement(previousSamples,nextSamples,page.getHeight());
            if(shift>=0&&shift<5)return Result.SAME;
            if(shift<0){if(strict)return Result.NO_MATCH;shift=page.getHeight();}
            int newLogicalHeight=logicalHeight+shift;
            double scale=Math.min(1.0,Math.min((double)MAX_HEIGHT/newLogicalHeight,Math.sqrt((double)MAX_PIXELS/((long)width*newLogicalHeight))));
            int outputWidth=Math.max(1,(int)(width*scale)),outputHeight=Math.max(1,(int)(newLogicalHeight*scale)),oldOutputHeight=Math.max(1,(int)(logicalHeight*scale));
            if(outputWidth<320||outputHeight<=oldOutputHeight||count>=100)return Result.LIMIT;
            Bitmap next=Bitmap.createBitmap(outputWidth,outputHeight,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(next);Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(combined,null,new Rect(0,0,outputWidth,oldOutputHeight),filter);
            c.drawBitmap(page,new Rect(0,page.getHeight()-shift,width,page.getHeight()),new Rect(0,oldOutputHeight,outputWidth,outputHeight),filter);
            combined.recycle();last.recycle();combined=next;last=page;previousSamples=nextSamples;logicalHeight=newLogicalHeight;count++;
            return Result.ADDED;
        }finally{if(page!=last&&!page.isRecycled())page.recycle();}
    }
    void reset(){if(combined!=null)combined.recycle();if(last!=null)last.recycle();combined=null;last=null;previousSamples=null;count=0;logicalHeight=0;}
}
