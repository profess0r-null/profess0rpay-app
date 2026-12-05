package com.profess0rpay.companion.activity;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.profess0rpay.companion.sync.*;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.view.FeatureUi;

public class SetupCheckActivity extends AppCompatActivity {
    private LinearLayout cards;
    @Override public void onCreate(Bundle state){super.onCreate(state);LinearLayout root=FeatureUi.page(this,"Phone setup");ScrollView scroll=new ScrollView(this);cards=FeatureUi.column(this);scroll.setVerticalScrollBarEnabled(false);cards.setPadding(0,FeatureUi.dp(this,12),0,0);scroll.addView(cards);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));}
    @Override protected void onResume(){super.onResume();render();}
    private boolean granted(String permission){return ContextCompat.checkSelfPermission(this,permission)==PackageManager.PERMISSION_GRANTED;}
    private void item(String title,String description,String action,Runnable run){LinearLayout card=FeatureUi.card(this);card.addView(FeatureUi.text(this,title,true));card.addView(FeatureUi.text(this,description,false));if(action!=null)card.addView(FeatureUi.button(this,action,run));cards.addView(card);}
    private void appSettings(){open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    private void open(Intent i){try{startActivity(i);}catch(ActivityNotFoundException e){new androidx.appcompat.app.AlertDialog.Builder(this).setMessage("This phone does not provide that settings screen. Open the app settings manually.").setPositiveButton("OK",null).show();}}
    private boolean expanded;
    private android.graphics.drawable.GradientDrawable surface(String color,int radius){
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();shape.setColor(android.graphics.Color.parseColor(color));shape.setCornerRadius(FeatureUi.dp(this,radius));return shape;
    }
    private void heading(String title){TextView heading=FeatureUi.text(this,title,false);heading.setTextSize(11);heading.setPadding(FeatureUi.dp(this,4),FeatureUi.dp(this,4),0,FeatureUi.dp(this,9));cards.addView(heading);}
    private void option(LinearLayout parent,String title,String status,Runnable action){
        if(parent.getChildCount()>0){android.view.View line=new android.view.View(this);line.setBackgroundColor(android.graphics.Color.parseColor("#F0F0F4"));parent.addView(line,new LinearLayout.LayoutParams(-1,FeatureUi.dp(this,1)));}
        LinearLayout row=new LinearLayout(this);row.setGravity(android.view.Gravity.CENTER_VERTICAL);row.setMinimumHeight(FeatureUi.dp(this,56));
        TextView label=FeatureUi.text(this,title,false);label.setTextColor(android.graphics.Color.parseColor("#292735"));label.setTextSize(13);row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        boolean ready=status.equals("Allowed")||status.equals("On")||status.equals("Ready")||status.equals("Connected");
        boolean optional=status.equals("Optional")||status.equals("Open");
        TextView value=FeatureUi.text(this,status,false);value.setTextSize(10);value.setTextColor(android.graphics.Color.parseColor(ready?"#267C63":optional?"#767285":"#9A681D"));
        value.setBackground(surface(ready?"#EDF7F2":optional?"#F3F2F7":"#FFF5E4",7));value.setGravity(android.view.Gravity.CENTER);value.setPadding(FeatureUi.dp(this,9),FeatureUi.dp(this,4),FeatureUi.dp(this,9),FeatureUi.dp(this,4));row.addView(value);
        if(action!=null){TextView arrow=FeatureUi.text(this,"\u203a",false);arrow.setTextSize(20);arrow.setPadding(FeatureUi.dp(this,8),0,0,0);row.addView(arrow);row.setClickable(true);row.setFocusable(true);row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#125E43FF")),null,surface("#FFFFFF",8)));row.setOnClickListener(v->action.run());}
        row.setContentDescription(title+", "+status);parent.addView(row);
    }
    private void render(){
        if(cards==null)return;cards.removeAllViews();PrefManager p=new PrefManager(this);
        boolean sms=granted(Manifest.permission.RECEIVE_SMS);
        PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);boolean battery=power!=null&&power.isIgnoringBatteryOptimizations(getPackageName());
        ActivityManager manager=(ActivityManager)getSystemService(ACTIVITY_SERVICE);boolean restricted=Build.VERSION.SDK_INT>=28&&manager!=null&&manager.isBackgroundRestricted();
        boolean reconnect=SyncState.reconnect(this);
        String title=!sms?"Allow SMS access":!p.isServiceEnabled()?"Sync is paused":reconnect?"Reconnect your website":!battery||restricted?"Review background access":!isNetworkConnected(this)?"Waiting for internet":"Your phone is ready";
        String note=!sms?"Allow payment messages to reach the app.":!p.isServiceEnabled()?"Turn on sync to send saved messages.":reconnect?"Connect again to continue sending.":!battery||restricted?"Check battery settings for reliable syncing.":!isNetworkConnected(this)?"Saved messages will sync when connected.":"All essential settings are enabled.";
        boolean ready=sms&&p.isServiceEnabled()&&!reconnect&&battery&&!restricted&&isNetworkConnected(this);
        LinearLayout intro=FeatureUi.card(this);intro.setOrientation(LinearLayout.HORIZONTAL);intro.setGravity(android.view.Gravity.CENTER_VERTICAL);intro.setBackground(surface(ready?"#EEF7F3":"#F4F1FF",18));
        TextView mark=FeatureUi.text(this,ready?"\u2713":"!",true);mark.setTextSize(22);mark.setGravity(android.view.Gravity.CENTER);mark.setPadding(0,0,0,0);mark.setTextColor(android.graphics.Color.parseColor(ready?"#267C63":"#2563EB"));mark.setBackground(surface("#FFFFFF",14));intro.addView(mark,new LinearLayout.LayoutParams(FeatureUi.dp(this,44),FeatureUi.dp(this,44)));
        LinearLayout introText=FeatureUi.column(this);introText.setPadding(FeatureUi.dp(this,12),0,0,0);TextView introTitle=FeatureUi.text(this,title,true);introTitle.setTextSize(15);introText.addView(introTitle);TextView introNote=FeatureUi.text(this,note,false);introNote.setTextSize(11);introNote.setPadding(0,0,0,0);introText.addView(introNote);intro.addView(introText,new LinearLayout.LayoutParams(0,-2,1));cards.addView(intro);
        heading("ESSENTIAL SETTINGS");
        LinearLayout basic=FeatureUi.card(this);
        option(basic,"SMS access",sms?"Allowed":"Allow",sms?null:()->ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.RECEIVE_SMS},101));
        option(basic,"Payment sync",p.isServiceEnabled()?"On":"Turn on",p.isServiceEnabled()?null:()->{p.setServiceEnabled(true);SyncScheduler.start(this);render();});
        option(basic,"Battery & background",battery&&!restricted?"Ready":"Review",battery&&!restricted?null:()->{if(restricted)appSettings();else open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));});
        if(reconnect)option(basic,"Website connection","Reconnect",()->startActivity(new Intent(this,LoginActivity.class).putExtra("reconnect",true)));
        cards.addView(basic);
        if(!isNetworkConnected(this))cards.addView(FeatureUi.text(this,"You're offline. Saved messages will wait for a connection.",false));
        LinearLayout optionalHeader=new LinearLayout(this);optionalHeader.setGravity(android.view.Gravity.CENTER_VERTICAL);optionalHeader.setMinimumHeight(FeatureUi.dp(this,48));optionalHeader.setPadding(FeatureUi.dp(this,4),0,FeatureUi.dp(this,4),0);
        TextView optionalLabel=FeatureUi.text(this,"Additional settings",true);optionalLabel.setTextSize(13);optionalHeader.addView(optionalLabel,new LinearLayout.LayoutParams(0,-2,1));TextView toggle=FeatureUi.text(this,expanded?"Hide  \u2212":"Show  +",false);toggle.setTextSize(12);toggle.setTextColor(android.graphics.Color.parseColor("#2563EB"));optionalHeader.addView(toggle);optionalHeader.setClickable(true);optionalHeader.setFocusable(true);optionalHeader.setOnClickListener(v->{expanded=!expanded;render();});cards.addView(optionalHeader);
        if(!expanded)return;
        LinearLayout more=FeatureUi.card(this);
        boolean phone=granted(Manifest.permission.READ_PHONE_STATE);
        option(more,"Automatic SIM detection",phone?"Allowed":"Optional",phone?null:()->ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.READ_PHONE_STATE},102));
        boolean listener=NotificationManagerCompat.getEnabledListenerPackages(this).contains(getPackageName());
        option(more,"Payment app notifications",listener?"Allowed":"Optional",()->open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        option(more,"Background access","Open",this::appSettings);
        option(more,"Internet connection",isNetworkConnected(this)?"Connected":"Offline",()->open(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
        cards.addView(more);
        TextView hint=FeatureUi.text(this,"SIM not detected? Choose it from Sync history.",false);hint.setTextSize(11);hint.setPadding(FeatureUi.dp(this,4),0,FeatureUi.dp(this,4),0);cards.addView(hint);
    }
    public static boolean isNetworkConnected(Context c){ConnectivityManager m=(ConnectivityManager)c.getSystemService(CONNECTIVITY_SERVICE);if(m==null)return false;Network n=m.getActiveNetwork();NetworkCapabilities cap=n==null?null:m.getNetworkCapabilities(n);return cap!=null&&(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)||cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)||cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN));}
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){super.onRequestPermissionsResult(requestCode,permissions,results);render();if(results.length>0&&results[0]!=PackageManager.PERMISSION_GRANTED)new androidx.appcompat.app.AlertDialog.Builder(this).setMessage("Permission was not granted. If Android no longer prompts, enable it in App settings.").setPositiveButton("App settings",(d,w)->appSettings()).setNegativeButton("Later",null).show();}
}
