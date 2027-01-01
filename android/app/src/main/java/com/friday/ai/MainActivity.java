package com.friday.ai;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String API = "https://friday-ai.onrender.com/api/chat";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout messages;
    private EditText prompt;
    private TextView status;
    private final JSONArray history = new JSONArray();
    private boolean autonomous = true;

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private Button button(String s) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackground(bg(0xff176b78, 14)); return b;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xff07131d); getWindow().setNavigationBarColor(0xff07131d);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        build();
    }
    private void build() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14),dp(12),dp(14),dp(10)); root.setBackgroundColor(0xff07131d);
        TextView brand=text("FRIDAY  /  AGENT WORKSPACE",20,0xff71e6e0,true);
        root.addView(brand);
        status=text("AUTONOMOUS MODE • approval required for external actions",11,0xff9cb5c2,false);
        status.setPadding(0,dp(5),0,dp(10)); root.addView(status);
        LinearLayout top=new LinearLayout(this); top.setOrientation(LinearLayout.HORIZONTAL);
        Button apps=button("＋ Open app"); Button mode=button("Autonomous: ON");
        top.addView(apps,new LinearLayout.LayoutParams(0,dp(44),1)); top.addView(mode,new LinearLayout.LayoutParams(0,dp(44),1));
        root.addView(top); apps.setOnClickListener(v->showApps());
        mode.setOnClickListener(v->{autonomous=!autonomous; mode.setText("Autonomous: "+(autonomous?"ON":"OFF")); status.setText(autonomous?"AUTONOMOUS MODE • approval required for external actions":"ASSIST MODE • suggestions only");});
        TextView workspace=text("WORKSPACE  •  Launch Godot, editor or another installed app. Android may show it beside FRIDAY in split-screen.",12,0xffa9c2ce,false);
        workspace.setPadding(dp(10),dp(10),dp(10),dp(10)); workspace.setBackground(bg(0xff102430,12));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,-2); wp.topMargin=dp(10); root.addView(workspace,wp);
        TextView heading=text("AGENT CHAT",13,0xff71e6e0,true); heading.setPadding(0,dp(12),0,dp(6)); root.addView(heading);
        ScrollView scroll=new ScrollView(this); messages=new LinearLayout(this); messages.setOrientation(LinearLayout.VERTICAL); scroll.addView(messages);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        addMessage("FRIDAY","Ready. Tell me what to build or change. I can plan and generate code; direct edits to another app's private project files need a folder-access bridge and are not enabled yet.");
        LinearLayout composer=new LinearLayout(this); composer.setOrientation(LinearLayout.HORIZONTAL);
        prompt=new EditText(this); prompt.setSingleLine(false); prompt.setTextColor(Color.WHITE); prompt.setHintTextColor(0xff78909c); prompt.setHint("Tell FRIDAY what to do…"); prompt.setPadding(dp(12),dp(8),dp(12),dp(8)); prompt.setBackground(bg(0xff142a36,16));
        Button send=button("Send");
        composer.addView(prompt,new LinearLayout.LayoutParams(0,dp(54),1)); LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(76),dp(54)); sp.leftMargin=dp(8); composer.addView(send,sp);
        root.addView(composer); send.setOnClickListener(v->sendMessage());
        setContentView(root);
    }
    private void addMessage(String who,String body) {
        TextView t=text(who+"\n"+body,14,0xffe5f1f4,false); t.setPadding(dp(12),dp(10),dp(12),dp(10)); t.setBackground(bg(who.equals("YOU")?0xff17404b:0xff122632,14));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(8); messages.addView(t,p);
    }
    private void sendMessage() {
        String q=prompt.getText().toString().trim(); if(q.isEmpty())return; prompt.setText(""); addMessage("YOU",q);
        try { history.put(new JSONObject().put("role","user").put("content",(autonomous?"You are FRIDAY autonomous planning agent. Produce a concrete step-by-step plan and code where useful. Do not claim to have modified files or controlled apps. Ask for explicit confirmation before destructive, purchase, account, message-send, or privacy-sensitive actions. ":"You are FRIDAY coding assistant. Suggest code and steps; do not claim execution. ") + q)); } catch(Exception ignored){}
        addMessage("FRIDAY","Working…");
        worker.execute(()->{
            String reply;
            try {
                JSONObject body=new JSONObject().put("messages",history).put("language","auto").put("provider","openrouter");
                HttpURLConnection c=(HttpURLConnection)new URL(API).openConnection(); c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(15000); c.setReadTimeout(120000); c.setRequestProperty("Content-Type","application/json");
                try(OutputStream os=c.getOutputStream()){os.write(body.toString().getBytes(StandardCharsets.UTF_8));}
                InputStream in=(c.getResponseCode()<400)?c.getInputStream():c.getErrorStream();
                ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n; while((n=in.read(buf))>0)out.write(buf,0,n);
                JSONObject data=new JSONObject(out.toString("UTF-8")); reply=data.optString("reply",data.optString("error","No response")); c.disconnect();
                history.put(new JSONObject().put("role","assistant").put("content",reply));
            } catch(Exception e){reply="Connection issue: "+e.getMessage()+". Check the FRIDAY server and chat API key.";}
            final String answer=reply; runOnUiThread(()->{ if(messages.getChildCount()>0)messages.removeViewAt(messages.getChildCount()-1); addMessage("FRIDAY",answer); });
        });
    }
    private void showApps() {
        PackageManager pm=getPackageManager(); List<ApplicationInfo> all=pm.getInstalledApplications(0); ArrayList<ApplicationInfo> launchable=new ArrayList<>();
        for(ApplicationInfo a:all) if(pm.getLaunchIntentForPackage(a.packageName)!=null && !a.packageName.equals(getPackageName())) launchable.add(a);
        Collections.sort(launchable,(a,b)->pm.getApplicationLabel(a).toString().compareToIgnoreCase(pm.getApplicationLabel(b).toString()));
        String[] names=new String[launchable.size()]; for(int i=0;i<names.length;i++)names[i]=pm.getApplicationLabel(launchable.get(i)).toString();
        new AlertDialog.Builder(this).setTitle("Open app beside FRIDAY").setItems(names,(d,which)->{
            Intent i=pm.getLaunchIntentForPackage(launchable.get(which).packageName);
            if(i!=null){i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT|Intent.FLAG_ACTIVITY_NEW_TASK); try{startActivity(i);}catch(Exception e){i.removeFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);startActivity(i);}}
        }).setNegativeButton("Cancel",null).show();
    }
    @Override protected void onDestroy(){super.onDestroy();worker.shutdownNow();}
}