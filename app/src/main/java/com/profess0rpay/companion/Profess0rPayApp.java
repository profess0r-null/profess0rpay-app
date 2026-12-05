package com.profess0rpay.companion;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

public class Profess0rPayApp extends Application {

    public static final String CHANNEL_ID = "profess0rpay_sync_channel";
    public static final String CHANNEL_NAME = "Profess0rPay 24/7 Automation Service";

    private static Profess0rPayApp instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        createNotificationChannel();
        registerNetworkRecovery();
        com.profess0rpay.companion.sync.SyncScheduler.start(this);
    }

    private android.net.ConnectivityManager.NetworkCallback networkRecovery;
    private void registerNetworkRecovery(){
        android.net.ConnectivityManager manager=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if(manager==null)return;
        networkRecovery=new android.net.ConnectivityManager.NetworkCallback(){
            private long lastKick;
            @Override public synchronized void onCapabilitiesChanged(android.net.Network network,android.net.NetworkCapabilities capabilities){
                if(!capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED))return;
                long now=android.os.SystemClock.elapsedRealtime();if(now-lastKick<3000)return;lastKick=now;
                com.profess0rpay.companion.sync.SyncScheduler.kick(Profess0rPayApp.this,true);
            }
        };
        try{manager.registerNetworkCallback(new android.net.NetworkRequest.Builder().addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),networkRecovery);}
        catch(RuntimeException ignored){/* Persistent recovery work remains available. */}
    }

    public static Profess0rPayApp getInstance() {
        return instance;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
            );
            serviceChannel.setDescription("Keeps Profess0rPay SMS and MFS synchronization active 24/7");
            serviceChannel.setShowBadge(false);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(serviceChannel);
            }
        }
    }
}
