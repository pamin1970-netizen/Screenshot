package com.pamin.captureflow;

/** End-of-page policy independent of Android UI, exercised by regression tests. */
final class AutoScrollPolicy {
    enum Observation { ADVANCED, UNCHANGED, UNMATCHED }
    enum Action { SCROLL, RETRY_FRAME, APPEND_FRAME, FINISH }
    private int unchanged, unmatchedRetries, swipeFailures;
    void reset(){unchanged=unmatchedRetries=swipeFailures=0;}
    Action observe(Observation observation,boolean moved){
        switch(observation){
            case ADVANCED: unchanged=unmatchedRetries=0;return Action.SCROLL;
            case UNMATCHED:
                unchanged=0;
                return unmatchedRetries++==0?Action.RETRY_FRAME:Action.APPEND_FRAME;
            case UNCHANGED:
                unmatchedRetries=0;
                if(moved){unchanged=0;return Action.APPEND_FRAME;}
                return ++unchanged>=4?Action.FINISH:Action.SCROLL;
            default:throw new IllegalStateException();
        }
    }
    int lane(){return (unchanged+swipeFailures)%4;}
    boolean swipeFailed(){return ++swipeFailures>=3;}
    void swipeSucceeded(){swipeFailures=0;}
}
