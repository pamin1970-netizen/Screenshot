package com.pamin.captureflow;
import static com.pamin.captureflow.AutoScrollPolicy.Action.*;
import static com.pamin.captureflow.AutoScrollPolicy.Observation.*;
public class AutoScrollPolicyTest{
 static void expect(String name,Object actual,Object expected){if(!actual.equals(expected))throw new AssertionError(name+": "+actual+" != "+expected);System.out.println(name+" passed");}
 public static void main(String[] args){
   var p=new AutoScrollPolicy();
   expect("first frame",p.observe(ADVANCED,false),SCROLL);
   expect("overlap failure retries",p.observe(UNMATCHED,true),RETRY_FRAME);
   expect("persistent mismatch appends instead of stopping",p.observe(UNMATCHED,true),APPEND_FRAME);
   expect("resume scrolling",p.observe(ADVANCED,true),SCROLL);
   expect("similar visible frames with confirmed motion",p.observe(UNCHANGED,true),APPEND_FRAME);
   expect("repeated content appended",p.observe(ADVANCED,true),SCROLL);
   for(int i=1;i<=3;i++){expect("bottom probe "+i,p.observe(UNCHANGED,false),SCROLL);expect("alternate swipe lane "+i,p.lane(),i);}
   expect("confirmed stationary end",p.observe(UNCHANGED,false),FINISH);
   p.reset();expect("cancelled swipe retried",p.swipeFailed(),false);expect("second cancelled swipe retried",p.swipeFailed(),false);expect("third cancelled swipe stops",p.swipeFailed(),true);
 }
}
