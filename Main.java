// SPDX-License-Identifier: GPL-3.0-or-later
package org.robot.iz;

import android.app.*;
import android.os.Bundle;
import android.widget.*;
import android.view.*;
import android.graphics.drawable.GradientDrawable;
import android.content.*;
import android.text.InputType;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class Main extends Activity {
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final int ink=0xff142e42, teal=0xff006e65;
    LinearLayout page,form,results;
    EditText email,password,code;
    Button start,send,copy;
    TextView status,report,local;
    Cloud cloud;
    JSONObject device;
    String summary="";
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout box(LinearLayout parent,int color){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18),dp(18),dp(18),dp(18));
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(18));l.setBackground(bg);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(14),0,0);parent.addView(l,p);return l;
    }
    TextView label(LinearLayout l,String s,int size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(5),0,dp(5));l.addView(v);return v;
    }
    Button button(LinearLayout l,String s,Runnable fn){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(-1);b.setTextSize(16);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(teal));b.setOnClickListener(v->fn.run());
        l.addView(b,-1,dp(58));return b;
    }
    EditText field(String s,int t){
        EditText e=new EditText(this);e.setHint(s);e.setTextColor(ink);e.setSingleLine();e.setInputType(t);
        e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);form.addView(e,-1,dp(56));return e;
    }
    public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(ink);
        SharedPreferences prefs=getSharedPreferences("local",MODE_PRIVATE);
        String id=prefs.getString("installation",null);
        if(id==null){id=UUID.randomUUID().toString().replace("-","");prefs.edit().putString("installation",id).apply();}
        cloud=new Cloud(id);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xffedf3f5);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(16),dp(20),dp(16),dp(28));
        scroll.addView(page);setContentView(scroll);
        label(page,"ROBOT İZ    /    01     •     TÜRKİYE",13,teal);
        label(page,"Bağlantı testi",30,ink);
        label(page,"Yalnızca okuma   ·   Hareket komutu yok",15,ink);
        status=label(page,"ECOVACS hesabınla giriş yap.",15,teal);
        form=box(page,-1);
        label(form,"Resmî olmayan test uygulaması. Giriş bilgileri doğrudan ECOVACS servislerine gönderilir. Parola ve oturum anahtarları diske yazılmaz.",14,ink);
        email=field("E-posta",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password=field("ECOVACS parolası",129);code=field("E-postadaki kod",129);
        code.setVisibility(View.GONE);
        send=button(form,"E-posta kodu iste",()->connect(true));send.setVisibility(View.GONE);
        start=button(form,"Giriş yap ve cihazları bul",()->connect(false));
        results=box(page,-1);results.setVisibility(View.GONE);
        report=label(results,"",16,ink);report.setLineSpacing(dp(4),1);
        copy=button(results,"Güvenli raporu kopyala",this::copyReport);
        local=label(results,"",14,teal);
        button(page,"Oturumu kapat ve çık",this::finishAndRemoveTask);
    }
    void copyReport(){
        ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Robot İz",summary));
        Toast.makeText(this,"Rapor kopyalandı",Toast.LENGTH_SHORT).show();
    }
    void ui(Runnable r){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())r.run();});}
    static String error(Exception e){
        if(e instanceof Cloud.Failure)return e.getMessage();
        if(e instanceof java.net.SocketTimeoutException)return "Zaman aşımı";
        if(e instanceof javax.net.ssl.SSLException)return "TLS bağlantısı kurulamadı";
        if(e instanceof java.io.IOException)return "Ağ bağlantısı kurulamadı";
        if(e instanceof java.security.GeneralSecurityException)return "Doğrulama anahtarı uyumsuz";
        return "Beklenmeyen yanıt";
    }
    void busy(boolean b){
        for(int i=0;i<form.getChildCount();i++)form.getChildAt(i).setEnabled(!b); if(code.getVisibility()==View.VISIBLE)email.setEnabled(false);
    }
    void connect(boolean requestCode){
        String mail=email.getText().toString().trim(),pass=password.getText().toString(),otp=code.getText().toString().trim();
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()||(!requestCode&&pass.isEmpty()&&otp.isEmpty())){
            status.setText("E-posta ve giriş bilgilerini kontrol et.");return;
        }
        password.setText("");code.setText("");busy(true);results.setVisibility(View.GONE);
        status.setText(requestCode?"Kod isteniyor…":"Bağlanıyor…");
        worker.execute(()->{
            try{
                if(requestCode){cloud.send(mail);ui(()->{busy(false);code.requestFocus();status.setText("Gelen kodu gir. Kodu kimseyle paylaşma.");});return;}
                cloud.login(mail,pass,otp);
                List<JSONObject> devices=cloud.list();
                if(devices.isEmpty())throw new Cloud.Failure("Uygun cihaz bulunamadı");
                ui(()->choose(devices));
            }catch(Exception e){
                String msg=error(e);
                ui(()->{
                    busy(false);
                    if(e instanceof Cloud.NeedCode){
                        send.setVisibility(View.VISIBLE);code.setVisibility(View.VISIBLE);password.setVisibility(View.GONE);
                        email.setEnabled(false);code.setEnabled(false);start.setEnabled(false);start.setText("Kodu doğrula ve bağlan");
                        status.setText("Yeni cihaz doğrulaması gerekiyor. Kod iste.");return;
                    }
                    if(requestCode)status.setText("Kod gönderimi doğrulanamadı.");
                    else status.setText("Bağlantı tamamlanamadı");
                    show("Robot İz 0.2 • TR\n"+cloud.step+" · "+msg);
                });
            }
        });
    }
    void show(String s){summary=s;report.setText(s);results.setVisibility(View.VISIBLE);}
    void choose(List<JSONObject> devices){
        form.setVisibility(View.GONE);email.setText("");status.setText("Bağlandı. T50S OMNI cihazını seç.");
        String[] names=new String[devices.size()];
        for(int i=0;i<names.length;i++){
            JSONObject d=devices.get(i);names[i]=d.optString("nick")+"   "+d.optString("deviceName",d.optString("name","Cihaz "+(i+1)));
        }
        new AlertDialog.Builder(this).setTitle("Hangi cihazı okuyalım?").setCancelable(false)
            .setItems(names,(dlg,i)->{device=devices.get(i);scan();}).setNegativeButton("Çık",(dlg,i)->finish()).show();
    }
    void scan(){
        show("Robot İz 0.2 • TR\nOturum ve cihaz listesi ✓");copy.setEnabled(false);
        worker.execute(()->{
            boolean gotJob=false;int success=0;
            for(Cloud.Read read:Cloud.Read.values()){
                if(Thread.currentThread().isInterrupted())return;
                if(gotJob&&read==Cloud.Read.LEGACY)continue;
                ui(()->status.setText(read.label+" okunuyor…"));
                long t=System.nanoTime();
                try{
                    JSONObject d=cloud.probe(device,read);
                    String s=describe(read,d);
                    if(read==Cloud.Read.JOB)gotJob=true;
                    long ms=(System.nanoTime()-t)/1000000;
                    success++;
                    ui(()->show(summary+"\n"+read.label+" · "+s+"  ("+ms+" ms)"));
                }catch(Exception e){
                    String msg=error(e);
                    ui(()->show(summary+"\n"+read.label+" · "+msg));
                }
            }
            int count=success;
            ui(()->{status.setText("Test bitti • "+count+"/5 yanıt okundu");copy.setEnabled(true);
                button(results,"Tekrar ölç",()->{results.removeViewAt(results.getChildCount()-1);local.setText("");scan();});});
        });
    }
    String describe(Cloud.Read read,JSONObject data)throws Exception{
        switch(read){
            case POWER:
                int n=data.getInt("value");if(n<0||n>100)throw new JSONException("value");return "%"+n;
            case DOCK:
                int state=data.getInt("isCharging");return state==1?"Şarj oluyor":state==0?"Şarj olmuyor":"Bilinmiyor";
            case MAP:return data.getJSONArray("info").length()+" kayıt";
            case POS:
                JSONArray arr=data.optJSONArray("deebotPos");
                JSONObject p=arr==null?data.getJSONObject("deebotPos"):arr.getJSONObject(0);
                if(p.optInt("invalid",0)!=0)throw new Cloud.Failure("Geçersiz konum");
                String coords="Yalnızca telefonda • X "+p.getInt("x")+"   Y "+p.getInt("y")+(p.has("a")?"   A "+p.getInt("a"):"");
                ui(()->local.setText(coords));
                return p.has("a")?"Konum ve yön var":"Konum var";
            default:
                switch(data.getString("state")){
                    case "idle":return "Boşta";
                    case "clean":case "cleaning":return "Temizliyor";
                    case "pause":case "paused":return "Duraklatıldı";
                    case "goCharging":case "returning":return "Dönüyor";
                    default:return "Durum yanıtı var";
                }
        }
    }
    protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
