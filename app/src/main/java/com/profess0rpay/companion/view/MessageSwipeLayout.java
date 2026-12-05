package com.profess0rpay.companion.view;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

/** Horizontal category gestures; vertical drags keep normal refresh/list scrolling. */
public class MessageSwipeLayout extends SwipeRefreshLayout {
    public interface OnCategorySwipe { void onSwipe(int direction); }
    private OnCategorySwipe listener;
    private float startX,startY;
    private boolean horizontal,vertical,cancelled;
    private final int slop;
    public MessageSwipeLayout(Context context,AttributeSet attrs){super(context,attrs);slop=ViewConfiguration.get(context).getScaledTouchSlop();}
    public void setOnCategorySwipe(OnCategorySwipe listener){this.listener=listener;}
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){startX=event.getX();startY=event.getY();horizontal=false;vertical=false;cancelled=false;}
        else if(action==MotionEvent.ACTION_POINTER_DOWN){cancelled=true;}
        else if(action==MotionEvent.ACTION_MOVE&&!cancelled&&!horizontal&&!vertical){
            float dx=Math.abs(event.getX()-startX),dy=Math.abs(event.getY()-startY);
            if(dx>slop&&dx>dy*1.4f){horizontal=true;getParent().requestDisallowInterceptTouchEvent(true);}
            else if(dy>slop){vertical=true;}
        }
        return super.dispatchTouchEvent(event);
    }
    @Override public void requestDisallowInterceptTouchEvent(boolean disallow){
        // Keep observing until the gesture has chosen an axis.
        if(!disallow||vertical)super.requestDisallowInterceptTouchEvent(disallow);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){return horizontal||super.onInterceptTouchEvent(event);}
    @Override public boolean onTouchEvent(MotionEvent event){
        if(!horizontal)return super.onTouchEvent(event);
        if(event.getActionMasked()==MotionEvent.ACTION_UP){
            float dx=event.getX()-startX;
            if(!cancelled&&Math.abs(dx)>Math.max(slop*3,FeatureUi.dp(getContext(),48))&&listener!=null)listener.onSwipe(dx<0?1:-1);
            getParent().requestDisallowInterceptTouchEvent(false);
        }else if(event.getActionMasked()==MotionEvent.ACTION_CANCEL){getParent().requestDisallowInterceptTouchEvent(false);}
        return true;
    }
}
