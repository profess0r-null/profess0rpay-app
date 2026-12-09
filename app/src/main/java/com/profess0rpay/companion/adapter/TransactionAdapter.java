package com.profess0rpay.companion.adapter;

import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.model.TransactionItem;
import com.profess0rpay.companion.view.FeatureUi;
import com.profess0rpay.companion.util.UiFeedback;
import java.util.*;
import java.util.regex.*;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {
    private final List<TransactionItem> list=new ArrayList<>();
    private static final String NUMBER="([0-9০-৯][0-9০-৯,.]*)";
    private static final Pattern[] AMOUNTS={
        Pattern.compile("(?:received(?:\\s+payment)?|cash\\s*in)\\s*(?:Tk\\.?|BDT|৳)\\s*"+NUMBER,Pattern.CASE_INSENSITIVE),
        Pattern.compile("Amount\\s*:\\s*(?:Tk\\.?|BDT|৳)?\\s*"+NUMBER,Pattern.CASE_INSENSITIVE),
        Pattern.compile("(?:Tk\\.?|BDT|৳)\\s*"+NUMBER+"\\s*(?:has\\s+been\\s+)?(?:received|deposit|credited)",Pattern.CASE_INSENSITIVE),
        Pattern.compile("(?:received|deposit|credited)\\s*(?:with\\s+|by\\s+)?(?:Tk\\.?|BDT|৳)?\\s*"+NUMBER,Pattern.CASE_INSENSITIVE),
        Pattern.compile("received\\s*"+NUMBER+"\\s*(?:Tk\\.?|BDT|৳)",Pattern.CASE_INSENSITIVE)
    };
    private static final Pattern REFERENCE=Pattern.compile("(?:trx\\s*id|txn\\s*id|tx\\s*id|transaction\\s*(?:id|number))\\s*[:#-]?\\s*([A-Z0-9]+)",Pattern.CASE_INSENSITIVE);
    private static String safe(String value){return value==null?"":value;}
    private static String amount(String body){for(Pattern p:AMOUNTS){Matcher m=p.matcher(safe(body));if(m.find())return "৳ "+m.group(1);}return "";}
    private static String reference(String body){Matcher m=REFERENCE.matcher(safe(body));return m.find()?m.group(1):"";}
    private static String sender(String name){String s=com.profess0rpay.companion.util.PrefManager.resolveDisplaySender(safe(name));return s.isEmpty()?"Payment message":s;}
    private static String sim(String value){String s=safe(value).toLowerCase(Locale.ROOT).replace(" ","");if(s.equals("1")||s.equals("sim1"))return "SIM 1";if(s.equals("2")||s.equals("sim2"))return "SIM 2";if(s.equals("app"))return "App notification";return "SIM unknown";}
    private static String state(TransactionItem item){String s=safe(item.getStatus()).toLowerCase(Locale.ROOT);return s.isEmpty()?"synced":s;}
    private static String label(TransactionItem item){String s=state(item);if(s.equals("needs_sim"))return "Choose SIM";if(s.equals("sent"))return "Synced";return s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1);}
    private static String time(String value){
        for(String pattern:new String[]{"MMM dd, yyyy hh:mm a","dd MMM, hh:mm a","yyyy-MM-dd HH:mm:ss"}){
            try{java.text.SimpleDateFormat input=new java.text.SimpleDateFormat(pattern,Locale.US);input.setLenient(false);java.text.ParsePosition position=new java.text.ParsePosition(0);Date date=input.parse(safe(value),position);
                if(date!=null&&position.getIndex()==safe(value).length())return new java.text.SimpleDateFormat("d MMM · h:mm a",Locale.getDefault()).format(date);
            }catch(RuntimeException ignored){}
        }return safe(value);
    }
    public void setData(List<TransactionItem> items){
        List<TransactionItem> incoming=items==null?Collections.emptyList():items;
        boolean same=list.size()==incoming.size();
        if(same)for(int i=0;i<list.size();i++){TransactionItem a=list.get(i),b=incoming.get(i);
            if(!Objects.equals(a.getId(),b.getId())||!Objects.equals(a.getMessage(),b.getMessage())||!Objects.equals(a.getStatus(),b.getStatus())||!Objects.equals(a.getReason(),b.getReason())||!Objects.equals(a.getSimSlot(),b.getSimSlot())||!Objects.equals(a.getSender(),b.getSender())||!Objects.equals(a.getTimestamp(),b.getTimestamp())){same=false;break;}}
        if(same)return;list.clear();list.addAll(incoming);notifyDataSetChanged();
    }
    @NonNull @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent,int type){return new ViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction,parent,false));}
    @Override public void onBindViewHolder(@NonNull ViewHolder h,int pos){
        TransactionItem item=list.get(pos);String money=amount(item.getMessage()),id=reference(item.getMessage());
        h.sender.setText(sender(item.getSender()));h.amount.setText(money.isEmpty()?"":money);h.amount.setVisibility(money.isEmpty()?View.GONE:View.VISIBLE);h.amount.setTextSize(15f);bindAvatar(h.avatar,sender(item.getSender()),item.getSender());
        h.reference.setText(id.isEmpty()?"No TrxID":"TrxID · "+id);h.reference.setVisibility(View.VISIBLE);
        h.message.setText(safe(item.getMessage()).replaceAll("\\s+"," ").trim());h.sim.setText(sim(item.getSimSlot())+" ·");h.time.setText(time(item.getTimestamp()));h.status.setText(label(item));
        int text=Color.parseColor("#8C6500"),background=Color.parseColor("#FFF5D9");String state=state(item);
        if(state.equals("stored")||state.equals("approved")){text=Color.parseColor("#2563EB");background=Color.parseColor("#EFF6FF");}
        else if(state.equals("used")||state.equals("sent")||state.equals("synced")){text=Color.parseColor("#14876B");background=Color.parseColor("#E5F6EF");}
        else if(state.equals("error")||state.equals("failed")){text=Color.parseColor("#C64758");background=Color.parseColor("#FFF0F2");}
        GradientDrawable badge=new GradientDrawable();badge.setColor(background);badge.setCornerRadius(FeatureUi.dp(h.itemView.getContext(),9));h.status.setBackground(badge);h.status.setTextColor(text);
        h.itemView.setOnClickListener(v->details(v.getContext(),item));
    }
    private static void bindAvatar(TextView avatar,String display,String raw){
        String key=(safe(raw)+" "+safe(display)).toLowerCase(Locale.ROOT);
        int fg=Color.parseColor("#2563EB"),bg=Color.parseColor("#EFF6FF");
        if(key.contains("bkash")){fg=Color.parseColor("#E2136E");bg=Color.parseColor("#FDE7F1");}
        else if(key.contains("nagad")){fg=Color.parseColor("#E8730C");bg=Color.parseColor("#FEF1E1");}
        else if(key.contains("rocket")){fg=Color.parseColor("#8C3494");bg=Color.parseColor("#F3E8F6");}
        else if(key.contains("upay")){fg=Color.parseColor("#B07D00");bg=Color.parseColor("#FFF6DA");}
        String name=safe(display).trim();
        avatar.setText(name.isEmpty()?"P":name.substring(0,1).toUpperCase(Locale.ROOT));
        avatar.setTextColor(fg);
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(bg);avatar.setBackground(circle);
    }
    private void details(Context c,TransactionItem item){
        BottomSheetDialog dialog=new BottomSheetDialog(c);
        View sheet=LayoutInflater.from(c).inflate(R.layout.sheet_payment_details,null);
        sheet.findViewById(R.id.btn_sheet_close).setOnClickListener(v->dialog.dismiss());
        String money=amount(item.getMessage()),id=reference(item.getMessage()),st=state(item);
        TextView tvAmount=sheet.findViewById(R.id.tv_sheet_amount);
        tvAmount.setText(money.isEmpty()?"Payment SMS":money);
        if(money.isEmpty())tvAmount.setTextSize(18f);
        TextView tvStatus=sheet.findViewById(R.id.tv_sheet_status);
        tvStatus.setText(label(item));
        int text=Color.parseColor("#8C6500"),bg=Color.parseColor("#FFF5D9");
        if(st.equals("stored")||st.equals("approved")){text=Color.parseColor("#1D4ED8");bg=Color.parseColor("#EBF2FF");}
        else if(st.equals("used")||st.equals("sent")||st.equals("synced")){text=Color.parseColor("#14876B");bg=Color.parseColor("#E5F6EF");}
        else if(st.equals("error")||st.equals("failed")){text=Color.parseColor("#C64758");bg=Color.parseColor("#FFF0F2");}
        GradientDrawable pill=new GradientDrawable();pill.setColor(bg);pill.setCornerRadius(FeatureUi.dp(c,10));tvStatus.setBackground(pill);tvStatus.setTextColor(text);
        ((TextView)sheet.findViewById(R.id.tv_sheet_sender)).setText(sender(item.getSender()));
        if(id.isEmpty()){sheet.findViewById(R.id.row_trx).setVisibility(View.GONE);sheet.findViewById(R.id.div_trx).setVisibility(View.GONE);}
        else{((TextView)sheet.findViewById(R.id.tv_sheet_trx)).setText(id);}
        ((TextView)sheet.findViewById(R.id.tv_sheet_sim)).setText(sim(item.getSimSlot()));
        ((TextView)sheet.findViewById(R.id.tv_sheet_time)).setText(safe(item.getTimestamp()));
        TextView tvReason=sheet.findViewById(R.id.tv_sheet_reason);
        if(!safe(item.getReason()).isEmpty()&&!"--".equals(item.getReason())){
            tvReason.setText(item.getReason());tvReason.setVisibility(View.VISIBLE);
            GradientDrawable rbg=new GradientDrawable();rbg.setColor(Color.parseColor("#FEF2F2"));rbg.setCornerRadius(FeatureUi.dp(c,10));tvReason.setBackground(rbg);
        }
        ((TextView)sheet.findViewById(R.id.tv_sheet_message)).setText(safe(item.getMessage()).trim());
        View btnCopyTrx=sheet.findViewById(R.id.btn_sheet_copy_trx);
        if(id.isEmpty()){btnCopyTrx.setVisibility(View.GONE);}
        else{btnCopyTrx.setOnClickListener(v->copy(c,"Transaction ID",id));}
        sheet.findViewById(R.id.btn_sheet_copy_msg).setOnClickListener(v->copy(c,"Payment message",safe(item.getMessage())));
        View btnHistory=sheet.findViewById(R.id.btn_sheet_sync_history);
        if(st.equals("pending")||st.equals("needs_sim")||st.equals("failed")){
            btnHistory.setVisibility(View.VISIBLE);
            btnHistory.setOnClickListener(v->{dialog.dismiss();c.startActivity(new Intent(c,com.profess0rpay.companion.activity.SyncHistoryActivity.class));});
        }
        ScrollView scroll=new ScrollView(c);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);scroll.addView(sheet);
        dialog.setContentView(scroll);
        dialog.setOnShowListener(d->{
            View container=dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if(container!=null)container.setBackgroundColor(Color.TRANSPARENT);
        });
        dialog.show();
    }
    private void copy(Context c,String title,String text){ClipboardManager clipboard=(ClipboardManager)c.getSystemService(Context.CLIPBOARD_SERVICE);if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText(title,text));if(android.os.Build.VERSION.SDK_INT<33)UiFeedback.show(c,"Copied");}}
    @Override public int getItemCount(){return list.size();}
    static class ViewHolder extends RecyclerView.ViewHolder{
        TextView sender,status,amount,reference,message,sim,time,avatar;
        ViewHolder(View v){super(v);sender=v.findViewById(R.id.tv_item_sender);status=v.findViewById(R.id.tv_item_status_badge);amount=v.findViewById(R.id.tv_item_amount);reference=v.findViewById(R.id.tv_item_reference);message=v.findViewById(R.id.tv_item_message);sim=v.findViewById(R.id.tv_item_sim);time=v.findViewById(R.id.tv_item_time);avatar=v.findViewById(R.id.tv_item_avatar);}
    }
}
