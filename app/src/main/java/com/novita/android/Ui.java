package com.novita.android;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small native update screen shared with the existing Android release flow. */
final class Ui {
    static int dp(Context context,int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    static LinearLayout column(Context context,int padding){
        LinearLayout view=new LinearLayout(context);view.setOrientation(LinearLayout.VERTICAL);
        int p=dp(context,padding);view.setPadding(p,p,p,p);return view;
    }
    static TextView text(Context context,String label,int size,boolean bold){
        TextView view=new TextView(context);view.setText(label);view.setTextSize(size);
        view.setPadding(0,dp(context,6),0,dp(context,6));if(bold)view.setTypeface(null,Typeface.BOLD);return view;
    }
    static Button button(Context context,String label,boolean primary,android.view.View.OnClickListener listener){
        Button view=new Button(context);view.setText(label);view.setAllCaps(false);view.setOnClickListener(listener);return view;
    }
}
