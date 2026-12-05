package com.profess0rpay.companion.util;
import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import androidx.core.content.ContextCompat;

public final class SimDetector {
    private static int number(Bundle b,String key){try{Object value=b.get(key);return value instanceof Number?((Number)value).intValue():Integer.parseInt(String.valueOf(value));}catch(Exception e){return -1;}}
    public static String detectSimSlot(Bundle extras){return detectSimSlot(null,extras);}
    public static String detectSimSlot(Context context,Bundle extras){
        if(extras==null)extras=new Bundle();
        int slot=number(extras,"android.telephony.extra.SLOT_INDEX");
        if(slot==0||slot==1)return Integer.toString(slot+1);
        if(context!=null&&ContextCompat.checkSelfPermission(context,Manifest.permission.READ_PHONE_STATE)==PackageManager.PERMISSION_GRANTED){
            try{
                SubscriptionManager manager=(SubscriptionManager)context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                for(String key:new String[]{"android.telephony.extra.SUBSCRIPTION_INDEX","subscription","subscription_id"}){
                    int subscription=number(extras,key);if(subscription<0||manager==null)continue;
                    SubscriptionInfo info=manager.getActiveSubscriptionInfo(subscription);
                    if(info!=null&&(info.getSimSlotIndex()==0||info.getSimSlotIndex()==1))return Integer.toString(info.getSimSlotIndex()+1);
                }
            }catch(RuntimeException ignored){ }
        }
        for(String key:new String[]{"slot","slotId","slot_id","slotIdx","simSlot","phone"}){
            if(!extras.containsKey(key))continue;slot=number(extras,key);
            if(slot==0||slot==1)return Integer.toString(slot+1);
        }
        // A single active subscription is unambiguous; never guess with two active SIMs.
        if(context!=null&&ContextCompat.checkSelfPermission(context,Manifest.permission.READ_PHONE_STATE)==PackageManager.PERMISSION_GRANTED){
            try{
                SubscriptionManager manager=(SubscriptionManager)context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                java.util.List<SubscriptionInfo> active=manager==null?null:manager.getActiveSubscriptionInfoList();
                if(active!=null&&active.size()==1){int only=active.get(0).getSimSlotIndex();if(only==0||only==1)return Integer.toString(only+1);}
            }catch(RuntimeException ignored){ }
        }
        return "unknown";
    }
}
