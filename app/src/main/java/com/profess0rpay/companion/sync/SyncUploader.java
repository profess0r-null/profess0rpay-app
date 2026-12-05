package com.profess0rpay.companion.sync;
import android.content.Context;
import android.util.Log;
import com.profess0rpay.companion.util.PrefManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.ReentrantLock;

/** App and WorkManager share this lock: never upload the same queue concurrently. */
public final class SyncUploader {
    public enum Outcome { DONE, RETRY, MORE }
    public interface StopSignal { boolean isStopped(); }
    private static final int MAX_ATTEMPTS = 12;
    private static final ReentrantLock LOCK=new ReentrantLock();
    private final Context context;
    private final StopSignal stopped;
    public SyncUploader(Context c,StopSignal stopped){this.context=c.getApplicationContext();this.stopped=stopped;}
    public Outcome run(){
        try{if(!LOCK.tryLock(1,java.util.concurrent.TimeUnit.SECONDS))return Outcome.RETRY;}
        catch(InterruptedException interrupted){Thread.currentThread().interrupt();return Outcome.RETRY;}
        try{return drain();}finally{LOCK.unlock();}
    }
    private boolean current(String owner){PrefManager p=new PrefManager(context);return !stopped.isStopped()&&p.isLoggedIn()&&p.isServiceEnabled()&&!SyncState.reconnect(context)&&owner.equals(SyncState.owner(p));}
    private Outcome drain(){
        Context c=context;PrefManager p=new PrefManager(c);String[] session=p.connectionSnapshot();String owner=SyncState.owner(session);
        if(!current(owner))return Outcome.DONE;
        try(Outbox db=new Outbox(c)){
            if(db.next(owner)==null){
                if(System.currentTimeMillis()-SyncState.lastVerified(c)>300000){
                    JSONObject account;
                    try { account=post(session,"heartbeat",null); }
                    catch(org.json.JSONException malformed){account=post(session,"account-information",null);}
                    if(rejected(account)){SyncState.error(c,owner,"Device connection expired. Reconnect to your portal.",true);return Outcome.DONE;}
                    if(!account.optBoolean("status"))return Outcome.RETRY;
                    SyncState.verified(c,owner,false);
                }
                return Outcome.DONE;
            }
            long deadline=android.os.SystemClock.elapsedRealtime()+60000;
            while(current(owner)&&android.os.SystemClock.elapsedRealtime()<deadline){
                Outbox.Item row=db.next(owner);if(row==null)return Outcome.DONE;
                if(!"1".equals(row.sim)&&!"2".equals(row.sim)){
                    db.requireSim(row);continue;
                }
                if(!db.attempted(row))continue;
                Log.i(SyncScheduler.LOG_TAG, "Upload started id=" + row.id + " attempt=" + (row.attempts + 1));
                try{
                    JSONObject answer=post(session,"sms-transmit-bulk",new JSONArray().put(row.payload()).toString());
                    if(!current(owner))return Outcome.DONE;
                    if(rejected(answer)){SyncState.error(c,owner,"Device connection expired. Reconnect to your portal.",true);return Outcome.DONE;}
                    if(answer.optBoolean("status") || "Duplicate Transaction".equalsIgnoreCase(answer.optString("title"))){
                        db.finish(row,"sent",answer.optBoolean("status")?"Accepted by website":"Already received by website");SyncState.verified(c,owner,true);
                        Log.i(SyncScheduler.LOG_TAG, "Server confirmed id=" + row.id);
                    }else if("Invalid or unknown MFS message".equalsIgnoreCase(answer.optString("title"))){
                        db.finish(row,"failed",answer.optString("title")+": "+answer.optString("message","Website rejected this message."));
                        SyncState.verified(c,owner,false);
                    }else{
                        String reason=answer.optString("message","Website temporarily refused this message.");
                        String nextState=(row.attempts+1>=MAX_ATTEMPTS)?"failed":"pending";
                        db.finish(row,nextState,reason);SyncState.error(c,owner,reason,false);
                        if("failed".equals(nextState))continue;
                        return Outcome.RETRY;
                    }
                }catch(Exception network){
                    String reason = safeError(network);
                    db.finish(row, "pending", reason);
                    SyncState.error(c, owner, reason, false);
                    Log.w(SyncScheduler.LOG_TAG, "Upload deferred id=" + row.id + " error=" + network.getClass().getSimpleName());
                    return Outcome.RETRY;
                }
            }
            try{db.pruneOldSent(owner);}catch(Exception ignored){}
            return current(owner)&&db.next(owner)!=null?Outcome.MORE:Outcome.DONE;
        }catch(Exception error){SyncState.error(c,owner,safeError(error),false);return Outcome.RETRY;}
    }
    public static boolean rejected(JSONObject json){
        String title=json.optString("title");
        return !json.optBoolean("status") && ("Authentication Failed".equalsIgnoreCase(title)||"Unauthorized".equalsIgnoreCase(title)||"invalid_token".equalsIgnoreCase(json.optString("code")));
    }
    private static String safeError(Exception error){
        if(error instanceof SocketTimeoutException)return "Website timed out. Pending messages are saved.";
        if(error instanceof UnknownHostException)return "Website cannot be reached. Check network and portal URL.";
        if(error instanceof javax.net.ssl.SSLException)return "Website certificate could not be verified.";
        return "Website unavailable or returned an invalid response. Pending messages are saved.";
    }
    private JSONObject post(String[] session,String action,String messages)throws Exception{
        URL address=new URL(com.profess0rpay.companion.network.PortalAddress.parse(session[0],session[1]).endpoint());
        if(!"https".equalsIgnoreCase(address.getProtocol()))throw new IOException("HTTPS is required");
        String form="action-companion="+URLEncoder.encode(action,"UTF-8")+"&token="+URLEncoder.encode(session[2],"UTF-8");
        java.util.Map<String,String> deviceInfo=new java.util.HashMap<>();
        com.profess0rpay.companion.network.DeviceInfo.append(context,deviceInfo);
        for(java.util.Map.Entry<String,String> field:deviceInfo.entrySet())
            form+="&"+URLEncoder.encode(field.getKey(),"UTF-8")+"="+URLEncoder.encode(field.getValue(),"UTF-8");
        if(messages!=null)form+="&sms_list="+URLEncoder.encode(messages,"UTF-8");
        return postAt(address,form.getBytes(StandardCharsets.UTF_8),0);
    }
    private JSONObject postAt(URL address,byte[] bytes,int redirects)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)address.openConnection();
        try{
            connection.setConnectTimeout(15000);connection.setReadTimeout(25000);connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
            connection.setRequestProperty("Accept","application/json");connection.setRequestProperty("User-Agent","Profess0rPay-Companion/"+com.profess0rpay.companion.BuildConfig.VERSION_NAME);
            connection.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream output=connection.getOutputStream()){output.write(bytes);}
            int status=connection.getResponseCode();
            if(status==301||status==302||status==307||status==308){
                String location=connection.getHeaderField("Location");
                if(location!=null&&redirects<2){
                    URL next=new URL(address,location);
                    if(next.getUserInfo()==null&&next.getHost().equalsIgnoreCase(address.getHost())&&next.getPort()==address.getPort()&&"https".equalsIgnoreCase(next.getProtocol())){
                        connection.disconnect();return postAt(next,bytes,redirects+1);
                    }
                }
                throw new IOException("Portal redirect requires correcting its URL");
            }
            if(status<200||status>=300)throw new IOException("HTTP "+status);
            try(InputStream input=connection.getInputStream();ByteArrayOutputStream body=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];int length;
                while((length=input.read(buffer))!=-1){if(body.size()+length>2097152)throw new IOException("Response too large");body.write(buffer,0,length);}
                return new JSONObject(new String(body.toByteArray(),StandardCharsets.UTF_8).replaceFirst("^\\uFEFF",""));
            }
        }finally{connection.disconnect();}
    }
}
