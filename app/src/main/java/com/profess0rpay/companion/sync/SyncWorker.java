package com.profess0rpay.companion.sync;
import android.content.Context;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import androidx.annotation.NonNull;
import androidx.work.*;
import androidx.core.app.NotificationCompat;
import com.profess0rpay.companion.Profess0rPayApp;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.activity.MainActivity;
import org.json.JSONObject;

public class SyncWorker extends Worker {
    public SyncWorker(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
    public static class Recovery extends Worker {
        public Recovery(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
        @NonNull @Override public Result doWork(){
            Context app=getApplicationContext();
            SmsInboxScanner.scanNow(app);
            SyncScheduler.kick(app,true);
            return Result.success();
        }
    }
    public static boolean rejected(JSONObject json){return SyncUploader.rejected(json);}
    @NonNull @Override public Result doWork(){
        long deadline=android.os.SystemClock.elapsedRealtime()+8*60*1000;
        SyncUploader uploader=new SyncUploader(getApplicationContext(),this::isStopped);
        while(!isStopped()){
            SyncUploader.Outcome outcome=uploader.run();
            if(outcome==SyncUploader.Outcome.DONE)return Result.success();
            if(outcome==SyncUploader.Outcome.RETRY||android.os.SystemClock.elapsedRealtime()>deadline)return Result.retry();
        }
        return Result.retry();
    }
    @NonNull @Override public ForegroundInfo getForegroundInfo(){
        Context c=getApplicationContext();
        PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification=new NotificationCompat.Builder(c,Profess0rPayApp.CHANNEL_ID).setSmallIcon(R.drawable.ic_profess0rpay_logo)
                .setContentTitle("Syncing payment messages").setContentText("Sending saved receipts securely").setContentIntent(open).setOngoing(true).setSilent(true).build();
        if(android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.Q){
            return new ForegroundInfo(2002,notification,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        }
        return new ForegroundInfo(2002,notification);
    }
}
