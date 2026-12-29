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
    Button start,send,copy,live,refresh,reset;
    LinearLayout board,settings;
    TextView mapTitle,stamp,headline,battery,job,mode,metric;
    Track track;
    ScrollView scroll;
    int generation, samples, changes, failures;
    boolean running, visible, hasCode, ready;
    long last, began, delaySum;
    String previous="", liveReport="", lastStamp="";
    final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    TextView status,report,local;
    Cloud cloud;
    JSONObject device;
    List<JSONObject> initial;
    String summary="";
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout box(LinearLayout parent,int color){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18),dp(18),dp(18),dp(18));
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(18));l.setBackground(bg);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(14),0,0);parent.addView(l,p);return l;
    }
    TextView label(LinearLayout l,String s,int size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(size>=20||size==12)v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);v.setPadding(0,dp(5),0,dp(5));l.addView(v);return v;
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
        scroll=new ScrollView(this);scroll.setBackgroundColor(0xffedf3f5);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(16),dp(20),dp(16),dp(28));
        scroll.addView(page);setContentView(scroll);
        LinearLayout hero=box(page,ink);
        label(hero,"ROBOT İZ    /    0.4     •     TÜRKİYE",12,0xff84e3d8);
        headline=label(hero,"Robotuna bağlan",24,-1);
        status=label(hero,"Yalnızca okuma  ·  Hareket komutu yok",14,0xffd9e6f1);
        form=box(page,-1);
        label(form,"ECOVACS hesabı",20,ink);
        label(form,"Türkiye bölgesindeki ana hesabını kullan.",14,ink);
        email=field("E-posta",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password=field("Şifre",129);code=field("E-postadaki kod",129);
        code.setVisibility(View.GONE);
        send=button(form,"E-posta kodu iste",()->connect(true));send.setVisibility(View.GONE);
        start=button(form,"Giriş yap",()->connect(false));
        reset=button(form,"Girişe dön",this::resetForm);reset.setVisibility(View.GONE);
        reset.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ink));
        label(form,"Bağımsız uygulama. Bilgilerin doğrudan ECOVACS’a iletilir. Şifren ve oturum anahtarların diske kaydedilmez.",13,0xff516677);
        board=box(page,-1);board.setVisibility(View.GONE);
        battery=label(board,"",16,teal);
        job=label(board,"",20,ink);
        mode=label(board,"",15,ink);
        mapTitle=label(board,"KONUM",12,teal);
        track=new Track(this);board.addView(track,-1,dp(220));
        local=label(board,"",14,ink);
        stamp=label(board,"",13,teal);
        live=button(board,"Canlı takibi başlat",()->{if(running)stop("Takip durdu");else beginLive();});
        metric=label(board,"",13,ink);
        settings=box(page,-1);settings.setVisibility(View.GONE);
        results=box(page,-1);results.setVisibility(View.GONE);
        report=label(results,"",15,ink);
        refresh=button(results,"Durumu yenile",this::scan);
        copy=button(results,"Güvenli raporu kopyala",this::copyReport);
        copy.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ink));
        button(page,"Çıkış yap",this::finishAndRemoveTask);
    }
    void resetForm(){
        hasCode=false;code.setText("");password.setText("");
        code.setVisibility(View.GONE);send.setVisibility(View.GONE);reset.setVisibility(View.GONE);
        password.setVisibility(View.VISIBLE);start.setText("Giriş yap");
        results.setVisibility(View.GONE);busy(false);status.setText("E-postanı kontrol edip yeniden giriş yap.");
    }
    void copyReport(){
        ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Robot İz",summary+liveReport));
        Toast.makeText(this,"Rapor kopyalandı",Toast.LENGTH_SHORT).show();
    }
    void ui(Runnable r){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())r.run();});}
    static String detail(Exception e){
        return e instanceof Cloud.Failure?e.getMessage():e.getClass().getSimpleName();
    }
    void busy(boolean b){
        for(int i=0;i<form.getChildCount();i++)form.getChildAt(i).setEnabled(!b);
        if(code.getVisibility()==View.VISIBLE){
            email.setEnabled(false);code.setEnabled(!b&&hasCode);start.setEnabled(!b&&hasCode);
        }
    }
    void connect(boolean requestCode){
        String mail=email.getText().toString().trim(),pass=password.getText().toString(),otp=code.getText().toString().trim();
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()||(!requestCode&&pass.isEmpty()&&otp.isEmpty())){
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches())email.setError("Geçerli bir e-posta adresi gir.");
            else if(code.getVisibility()==View.VISIBLE)code.setError("E-postana gelen kodu gir.");
            else password.setError("Şifreni gir.");return;
        }
        password.setText("");code.setText("");busy(true);scroll.smoothScrollTo(0,0);results.setVisibility(View.GONE);
        status.setText(requestCode?"Kod isteniyor…":"Bağlanıyor…");
        worker.execute(()->{
            try{
                if(requestCode){cloud.send(mail);ui(()->{hasCode=true;busy(false);send.setText("Yeni kod iste");code.requestFocus();status.setText("Gelen kodu gir. Kodu kimseyle paylaşma.");});return;}
                cloud.login(mail,pass,otp);
                List<JSONObject> devices=cloud.list();
                if(devices.isEmpty())throw new Cloud.Failure("Uygun cihaz bulunamadı");
                ui(()->choose(devices));
            }catch(Exception e){
                String msg=Cloud.friendly(e);
                ui(()->{
                    busy(false);
                    if(e instanceof Cloud.NeedCode){
                        reset.setVisibility(View.VISIBLE);send.setVisibility(View.VISIBLE);code.setVisibility(View.VISIBLE);password.setVisibility(View.GONE);
                        email.setEnabled(false);code.setEnabled(false);start.setEnabled(false);start.setText("Kodu doğrula ve bağlan");
                        status.setText("Yeni cihaz doğrulaması gerekiyor. Kod iste.");return;
                    }
                    status.setText(msg);
                    if(code.getVisibility()==View.VISIBLE)reset.setVisibility(View.VISIBLE);
                    summary="Robot İz 0.4 • TR\n"+cloud.step+" · "+detail(e);
                    results.setVisibility(View.VISIBLE);refresh.setVisibility(View.GONE);
                    report.setText(cloud.step+" · "+msg);copy.setEnabled(true);
                });
            }
        });
    }

    void choose(List<JSONObject> devices){
        form.setVisibility(View.GONE);email.setText("");status.setText("Bağlandı. T50S OMNI cihazını seç.");
        headline.setText("DEEBOT T50S OMNI");
        initial=devices;
        JSONObject first=devices.get(0);
        boolean same=true;
        for(JSONObject d:devices)if(!Cloud.related(d,first))same=false;
        if(same){device=first;scan();return;}
        String[] names=new String[devices.size()];
        for(int i=0;i<names.length;i++){
            JSONObject d=devices.get(i);
            names[i]="#"+(i+1)+"  "+Cloud.title(d)+"  ·  "+Cloud.state(d);
        }
        new AlertDialog.Builder(this).setTitle("Aynı adlı kayıtlar birlikte sınanır").setCancelable(false)
            .setItems(names,(dlg,i)->{device=devices.get(i);scan();}).setNegativeButton("Çık",(dlg,i)->finish()).show();
    }
    void finishScan(String message){
        status.setText(message);copy.setEnabled(true);refresh.setEnabled(true);
        live.setEnabled(ready);report.setText(ready?"Sadece durum bilgilerini okur. Raporda ev planı, hesap bilgileri ve koordinatlar bulunmaz.":message);
    }
    void scan(){
        stop("Takip durdu");
        ready=false;liveReport="";summary="Robot İz 0.4 • TR";
        board.setVisibility(View.GONE);settings.removeAllViews();settings.setVisibility(View.GONE);
        results.setVisibility(View.VISIBLE);copy.setEnabled(false);refresh.setVisibility(View.VISIBLE);refresh.setEnabled(false);
        status.setText("Robot aranıyor…");report.setText("Durum bilgileri yükleniyor…");
        scroll.smoothScrollTo(0,0);track.reset();last=0;
        worker.execute(()->{
            Cloud.Match match;
            try{
                List<JSONObject> devices=initial;initial=null;
                match=cloud.resolve(devices==null?cloud.refresh():devices,device);
            }catch(Exception e){
                ui(()->{summary+="\nBağlantı · "+detail(e);finishScan(Cloud.friendly(e));});return;
            }
            ui(()->summary+=match.report.toString());
            if(match.device==null){
                ui(()->finishScan("Robota erişilemedi. ECOVACS HOME’da bağlantıyı kontrol et. Sonra durumu yenile."));return;
            }
            device=match.device;
            String profile=device.optString("class","");
            String profileNote=profile.matches("[a-z0-9]{6}")?"\nModel sınıfı · "+profile:"";
            String region=cloud.region.equals("EU")?"Avrupa":"Asya";
            ui(()->{
                headline.setText(Cloud.title(device).isEmpty()?"Robotum":Cloud.title(device));
                board.setVisibility(View.VISIBLE);settings.setVisibility(View.VISIBLE);
                label(settings,"SON OKUNAN AYARLAR",12,teal);
                battery.setText("Pil  %"+match.battery.optInt("value")+"    ·    "+region);
                summary+=profileNote+"\nPil · %"+match.battery.optInt("value");
                job.setText("Görev okunuyor…");mode.setText("");local.setText("");stamp.setText("");
                metric.setText("Takip yalnızca bu ekran açıkken çalışır. Robotu hareket ettirmez.");
                mapTitle.setText("KONUM   /   Plan bekleniyor");live.setEnabled(false);
            });
            String mid="";
            for(Cloud.Read read:new Cloud.Read[]{Cloud.Read.DOCK,Cloud.Read.JOB,Cloud.Read.MODE,Cloud.Read.POS,
                    Cloud.Read.FAN,Cloud.Read.WATER,Cloud.Read.LOCK,Cloud.Read.MAP}){
                if(Thread.currentThread().isInterrupted())return;
                ui(()->status.setText(read.label+" okunuyor…"));
                try{
                    JSONObject data;
                    try{data=cloud.probe(device,read);}
                    catch(Exception e){
                        if(read!=Cloud.Read.JOB)throw e;
                        data=cloud.probe(device,Cloud.Read.LEGACY);
                    }
                    if(read==Cloud.Read.MAP)mid=Plan.current(data.getJSONArray("info"));
                    if(read==Cloud.Read.POS){
                        int[] pos=position(data);
                        ui(()->setPosition(pos));
                    }
                    String value=describe(read,data);
                    ui(()->{summary+="\n"+read.label+" · "+value;display(read,value);});
                }catch(Exception e){
                    ui(()->{summary+="\n"+read.label+" · "+detail(e);display(read,Cloud.friendly(e));});
                }
            }
            ui(()->status.setText("Kat planı okunuyor…"));
            Plan plan=Plan.read(cloud,device,mid);
            ui(()->{
                track.setPlan(plan);summary+="\n"+plan.note;
                mapTitle.setText(plan.hasMap()?plan.note:"Konum izi · Kat planı okunamadı");
                ready=true;finishScan("Bağlı   ·   "+region+"   ·   Salt okunur");
            });
        });
    }
    void display(Cloud.Read r,String value){
        switch(r){
            case DOCK:battery.append("   ·   "+value);break;
            case JOB:job.setText(value);break;
            case MODE:mode.setText("Mod   ·   "+value);break;
            case POS:if(last==0)local.setText(value);break;
            default:label(settings,r.label+"   ·   "+value,15,ink);
        }
    }
    static String describe(Cloud.Read read,JSONObject data)throws Exception{
        switch(read){
            case DOCK:return data.getInt("isCharging")==1?"Şarj oluyor":"Şarj olmuyor";
            case MAP:
                JSONArray a=data.getJSONArray("info");int n=0;
                for(int i=0;i<a.length();i++){
                    JSONObject m=a.optJSONObject(i);
                    if(m!=null&&m.optInt("built",0)==1&&!"0".equals(m.optString("mid","0")))n++;
                }
                return n+" oluşturulmuş / "+a.length()+" kayıt";
            case POS:return position(data)[2]==Integer.MIN_VALUE?"Konum var":"Konum ve yön var";
            case JOB:
                JSONObject clean=data.optJSONObject("cleanState");
                String s=clean==null?"":clean.optString("motionState");
                if("pause".equals(s))return "Duraklatıldı";
                if("goCharging".equals(s))return "İstasyona dönüyor";
                switch(data.getString("state")){
                    case "idle":return "Boşta";
                    case "washing":return "Yıkama";
                    case "clean":case "cleaning":return "Temizliyor";
                    case "pause":case "paused":return "Duraklatıldı";
                    case "returning":case "goCharging":return "İstasyona dönüyor";
                    default:return "Görev tanınmadı";
                }
            default:return Cloud.setting(read,data);
        }
    }
    static int[] position(JSONObject data)throws Exception{
        JSONArray arr=data.optJSONArray("deebotPos");
        JSONObject p=arr==null?data.optJSONObject("deebotPos"):arr.optJSONObject(0);
        if(p==null||p.optInt("invalid",0)!=0)throw new Cloud.Failure("Konum belirlenemedi. Robotun yerini bulmasını bekle ve yenile.");
        return new int[]{p.getInt("x"),p.getInt("y"),p.optInt("a",Integer.MIN_VALUE)};
    }
    void setPosition(int[] pos){
        boolean direction=pos[2]!=Integer.MIN_VALUE;
        track.position(pos[0],pos[1],direction?pos[2]:Float.NaN);
        last=android.os.SystemClock.elapsedRealtime();
        local.setText("X  "+pos[0]+"     Y  "+pos[1]+(direction?"     Yön  "+pos[2]+"°":"     Yön yok"));
        lastStamp=android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis()).toString();
        stamp.setText("Son ölçüm   "+lastStamp);
        if(!running){track.fresh=false;return;}
        String next=Arrays.toString(pos);
        if(samples>0&&!previous.equals(next))changes++;
        previous=next;samples++;
        long gap=samples<2?0:(last-began)/(samples-1);
        if(samples==1)began=last;
        metric.setText(samples+" ölçüm  ·  "+changes+" değişim  ·  "+delaySum/samples+" ms ortalama yanıt");
        liveReport="\nTakip · "+samples+" ölçüm · "+changes+" konum/yön değişimi · "+gap+" ms aralık · "+delaySum/samples+" ms yanıt";
    }
    void beginLive(){
        running=true;int token=++generation;
        samples=changes=failures=0;delaySum=0;previous="";liveReport="";
        live.setText("Takibi durdur");refresh.setEnabled(false);status.setText("Canlı konum  ·  Diğer bilgiler son ölçüme ait");
        metric.setText("Konum bekleniyor…");poll(token);
    }
    void poll(int token){
        if(!visible||!running||token!=generation)return;
        worker.execute(()->{
            long t=android.os.SystemClock.elapsedRealtime();
            try{
                int[] point=position(cloud.probe(device,Cloud.Read.POS));
                long ms=android.os.SystemClock.elapsedRealtime()-t;
                ui(()->{
                    if(token!=generation||!running)return;
                    failures=0;delaySum+=ms;setPosition(point);
                    timer.postDelayed(()->poll(token),Math.max(500,2000-ms));
                    long sampleTime=last;
                    timer.postDelayed(()->{
                        if(running&&token==generation&&sampleTime==last){
                            track.fresh=false;track.invalidate();metric.setText("Veri gecikti. Son konum gösteriliyor.");
                        }
                    },5000);
                });
            }catch(Exception e){
                ui(()->{
                    if(token!=generation||!running)return;
                    track.fresh=false;track.invalidate();metric.setText(Cloud.friendly(e));
                    liveReport+="\nTakip · "+detail(e);
                    if(++failures>=2||e instanceof Cloud.Failure)stop("Takip durdu");
                    else timer.postDelayed(()->poll(token),4000);
                });
            }
        });
    }
    void stop(String message){
        generation++;running=false;timer.removeCallbacksAndMessages(null);
        track.fresh=false;track.invalidate();live.setText("Canlı takibi başlat");
        refresh.setEnabled(true);
        if(ready)status.setText("Takip kapalı  ·  Son ölçüm");
        if(last!=0)stamp.setText(message+" · "+lastStamp);
    }
    protected void onStart(){super.onStart();visible=true;}
    protected void onStop(){visible=false;if(running)stop("Takip durdu");super.onStop();}
    protected void onDestroy(){timer.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
}
