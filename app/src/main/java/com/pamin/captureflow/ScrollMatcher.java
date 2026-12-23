package com.pamin.captureflow;

/** Android-independent row-match algorithm; negative result means no reliable overlap. */
final class ScrollMatcher {
    static final int COLS=48;
    static int displacement(int[] oldPixels,int[] newPixels,int height){
        // Check unchanged screen first. Ignore a tiny amount of dynamic UI.
        double unchanged=score(oldPixels,newPixels,height,0);
        if(unchanged<1.25&&almostIdentical(oldPixels,newPixels,height))return 0;
        int max=Math.max(0,(int)(height*.82));
        int best=-1;double bestScore=Double.MAX_VALUE;
        for(int shift=1;shift<=max;shift++){
            double v=score(oldPixels,newPixels,height,shift)+2.5*shift/height;
            if(v<bestScore){bestScore=v;best=shift;}
        }
        if(best<0||bestScore>18.0||bestScore>=unchanged*.87)return -1;
        return best;
    }
    private static boolean almostIdentical(int[] a,int[] b,int height){
        int start=Math.max(1,height/8)*COLS,end=(height-Math.max(1,height/8))*COLS;
        int changed=0,total=0;
        for(int i=start;i<end;i+=2){
            int v=a[i],w=b[i];total++;
            int diff=Math.max(Math.abs(((v>>16)&255)-((w>>16)&255)),Math.max(Math.abs(((v>>8)&255)-((w>>8)&255)),Math.abs((v&255)-(w&255))));
            if(diff>20)changed++;
        }
        return changed<=Math.max(4,total/250);
    }
    private static double score(int[] a,int[] b,int height,int shift){
        // Ignore thin sticky headers/footers and weight non-white / detailed pixels.
        int margin=Math.min(height/9,Math.max(12,(height-shift)/6));
        int top=margin,end=height-shift-margin;
        if(end<=top)return Double.MAX_VALUE;
        long weighted=0,weights=0;
        int step=Math.max(1,(end-top)/90);
        for(int y=top;y<end;y+=step){
            int p=(y+shift)*COLS,q=y*COLS;
            for(int x=0;x<COLS;x++){
                int v=a[p+x],w=b[q+x];
                int vr=(v>>16)&255,vg=(v>>8)&255,vb=v&255,wr=(w>>16)&255,wg=(w>>8)&255,wb=w&255;
                int diff=Math.abs(vr-wr)+Math.abs(vg-wg)+Math.abs(vb-wb);
                int complexity=(Math.abs(vr-127)+Math.abs(vg-127)+Math.abs(vb-127)<300||
                    Math.abs(wr-127)+Math.abs(wg-127)+Math.abs(wb-127)<300)?3:1;
                if(x>0&&(Math.abs(v-a[p+x-1])>1200||Math.abs(w-b[q+x-1])>1200))complexity+=2;
                weighted+=(long)diff*complexity;weights+=3L*complexity;
            }
        }
        return weights>0?(double)weighted/weights:Double.MAX_VALUE;
    }
}
