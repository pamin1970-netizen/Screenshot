package com.pamin.captureflow;
import java.util.Random;
import java.util.Arrays;
public class ScrollMatcherTest{
 static final int H=1200,C=ScrollMatcher.COLS;
 static int[] page=new int[(H*3)*C];
 static int[] window(int start){
   return Arrays.copyOfRange(page,start*C,(start+H)*C);
 }
 static void check(String name,int actual,int expected){
     if(actual!=expected)throw new AssertionError(name+": expected "+expected+" got "+actual);
     System.out.println(name+" passed: "+actual);
 }
 public static void main(String[] args){
   Random r=new Random(14);
   for(int i=0;i<page.length;i++){int v=r.nextInt(256); page[i]=0xff000000|v*0x010101;}
   int[] a=window(0),b=window(413);
   check("exact overlap",ScrollMatcher.displacement(a,b,H),413);
   check("unchanged end",ScrollMatcher.displacement(a,a.clone(),H),0);
   check("unrelated frame",ScrollMatcher.displacement(a,window(1800),H),-1);
   int[] c=window(318);
   for(int y=0;y<60;y++)for(int x=0;x<C;x++){a[y*C+x]=0xffececec;c[y*C+x]=0xffececec;}
   for(int y=H-55;y<H;y++)for(int x=0;x<C;x++){a[y*C+x]=0xffdddddd;c[y*C+x]=0xffdddddd;}
   check("sticky header and footer",ScrollMatcher.displacement(a,c,H),318);
 }
}
