package com.profess0rpay.companion.view;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import androidx.core.content.res.ResourcesCompat;
import com.google.android.material.button.MaterialButton;
import com.profess0rpay.companion.R;

public final class FeatureUi {
    public static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    public static LinearLayout column(Context c){LinearLayout v=new LinearLayout(c);v.setOrientation(LinearLayout.VERTICAL);return v;}
    public static TextView text(Context c,String value,boolean title){
        TextView t=new TextView(c);t.setText(value);t.setTextSize(title?17:13);t.setTextColor(Color.parseColor(title?"#161619":"#7C8595"));
        t.setTypeface(ResourcesCompat.getFont(c,title?R.font.poppins_semibold:R.font.poppins_medium));t.setPadding(0,dp(c,5),0,dp(c,5));return t;
    }
    public static LinearLayout card(Context c){
        LinearLayout card=column(c);int pad=dp(c,14);card.setPadding(pad,pad,pad,pad);
        GradientDrawable background=new GradientDrawable();background.setColor(Color.WHITE);background.setCornerRadius(dp(c,18));card.setBackground(background);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(c,12);card.setLayoutParams(lp);return card;
    }
    public static MaterialButton button(Context c,String title,Runnable action){
        MaterialButton b=new MaterialButton(c);b.setText(title);b.setTextSize(13);b.setAllCaps(false);b.setLetterSpacing(0);b.setCornerRadius(dp(c,22));
        b.setTypeface(ResourcesCompat.getFont(c,R.font.poppins_medium));b.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#2563EB")));b.setTextColor(Color.WHITE);
        b.setOnClickListener(v->action.run());return b;
    }
    public static MaterialButton link(Context c,String title,Runnable action){
        MaterialButton b=button(c,title,action);b.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        b.setTextColor(Color.parseColor("#2563EB"));b.setElevation(0);b.setStateListAnimator(null);return b;
    }
    public static LinearLayout page(androidx.appcompat.app.AppCompatActivity activity,String title){
        LinearLayout root=column(activity);root.setBackgroundColor(Color.parseColor("#F8F8F8"));int pad=dp(activity,14);root.setPadding(pad,pad,pad,pad);
        LinearLayout toolbar=new LinearLayout(activity);toolbar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ImageButton back=new ImageButton(activity);back.setImageResource(R.drawable.ic_arrow_back);back.setBackgroundResource(R.drawable.ref_back);
        back.setContentDescription("Back");back.setPadding(dp(activity,13),dp(activity,13),dp(activity,13),dp(activity,13));
        back.setOnClickListener(v->activity.finish());toolbar.addView(back,new LinearLayout.LayoutParams(dp(activity,44),dp(activity,44)));
        TextView heading=text(activity,title,true);heading.setPadding(dp(activity,12),0,0,0);toolbar.addView(heading,new LinearLayout.LayoutParams(0,-2,1));root.addView(toolbar);
        activity.setContentView(root);return root;
    }
}
