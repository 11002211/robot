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
    volatile int generation;
    Button stopTest;
    TextView response;
    boolean checking,tested;
    String stopReport="",task="",work="",power="",regionLabel="",dock="";
    final EnumMap<Cloud.Read,String> latest=new EnumMap<>(Cloud.Read.class);
    int samples, changes, failures;
    volatile boolean running,visible;
    boolean hasCode,ready;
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
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(12),dp(0),dp(12),dp(28));
        scroll.addView(page);setContentView(scroll);
        hero=box(page,ink);
        label(hero,"ROBOT İZ    /    0.6     •     TÜRKİYE",12,0xff84e3d8);
        headline=label(hero,"Robotuna bağlan",21,-1);
        status=label(hero,"Canlı konum ve durum takibi",14,0xffd9e6f1);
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
        controls();
        stopTest=button(results,"Dur komutunu sına",this::requestStopTest);
        stopTest.setVisibility(View.GONE);
        response=label(results,"",14,ink);
        report=label(results,"",15,ink);
        refresh=button(results,"Durumu yenile",this::scan);
        copy=button(results,"Güvenli raporu kopyala",this::copyReport);
        copy.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ink));
        Button exit=button(page,"Çıkış yap",()->new AlertDialog.Builder(this).setTitle("Uygulamadan çıkılsın mı?").setMessage("Robotun görevi devam edebilir.").setPositiveButton("Çık",(d,i)->finishAndRemoveTask()).setNegativeButton("Vazgeç",null).show());
        exit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ink));
    }
    LinearLayout tools,drive,hero,nav;
    Button go,area,chooseMode,home,pause,end,tabMap,tabInfo;
    TextView target,notice;
    int currentMode=-1, step=100;
    String activeId="",commandLog="";
    boolean sending,details;
    LinearLayout row(LinearLayout parent){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER);
        parent.addView(l,-1,-2);return l;
    }
    Button chip(LinearLayout parent,String text,int color,Runnable action){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setTextSize(14);b.setPadding(dp(3),0,dp(3),0);
        b.setTextColor(color==pale?ink:-1);b.setElevation(0);b.setStateListAnimator(null);
        tint(b,color);b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);
        lp.setMargins(dp(2),dp(3),dp(2),dp(3));parent.addView(b,lp);return b;
    }
    final int pale=0xffe5eef4;
    void tint(Button b,int color){
        GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(12));bg.setColor(color);
        b.setBackground(bg);b.setTextColor(color==pale?ink:-1);
    }
    void showDetails(boolean value){
        details=value;
        board.setVisibility(value?View.GONE:View.VISIBLE);
        tools.setVisibility(value?View.VISIBLE:View.GONE);
        settings.setVisibility(value?View.VISIBLE:View.GONE);
        results.setVisibility(value?View.VISIBLE:View.GONE);
        tint(tabMap,value?pale:ink);tint(tabInfo,value?ink:pale);
        scroll.smoothScrollTo(0,0);
    }
    void controls(){
        nav=row(page);nav.setVisibility(View.GONE);
        tabMap=chip(nav,"Harita ve kontrol",ink,()->showDetails(false));
        tabInfo=chip(nav,"Ayarlar ve rapor",pale,()->showDetails(true));
        board=box(page,-1);board.setPadding(dp(10),dp(8),dp(10),dp(12));board.setVisibility(View.GONE);
        job=label(board,"",20,ink);
        battery=label(board,"",13,teal);
        mode=label(board,"",14,ink);
        track=new Track(this);board.addView(track,-1,dp(226));track.changed=this::targetChanged;
        track.setContentDescription("Kat planı. Hedef seçmek için dokun, yakınlaştırmak için iki parmağını aç.");
        LinearLayout zoom=row(board);
        chip(zoom,"−",pale,()->track.zoomAt(track.zoom/1.6f,track.getWidth()/2f,track.getHeight()/2f));
        chip(zoom,"Sığdır",pale,()->track.zoomAt(1,0,0));
        chip(zoom,"+",pale,()->track.zoomAt(track.zoom*1.6f,track.getWidth()/2f,track.getHeight()/2f));
        chip(zoom,"Seçimi sil",pale,()->{track.selected=false;track.invalidate();targetChanged();});
        live=chip(row(board),"Canlı takibi başlat",teal,()->{if(running)stop("Takip durdu");else beginLive();});
        notice=label(board,"",14,teal);notice.setVisibility(View.GONE);
        LinearLayout actions=row(board);
        pause=chip(actions,"Duraklat",ink,()->{
            if("Duraklatıldı".equals(job.getText().toString()))confirm(Cloud.Action.RESUME,-1);
            else issue(Cloud.Action.PAUSE,-1);
        });
        end=chip(actions,"Bitir",0xffa6363e,()->confirm(Cloud.Action.END,-1));
        home=chip(actions,"İstasyon",ink,()->confirm(Cloud.Action.HOME,-1));
        drive=new LinearLayout(this);drive.setOrientation(LinearLayout.VERTICAL);board.addView(drive,-1,-2);
        target=label(drive,"Haritada bir hedef seç",14,ink);
        LinearLayout sendRow=row(drive);
        go=chip(sendRow,"Hedefe git",teal,()->confirm(Cloud.Action.GO,-1));
        area=chip(sendRow,"Alanı temizle",teal,()->confirm(Cloud.Action.AREA,currentMode));
        LinearLayout sizes=row(drive);
        chip(sizes,"Alan boyutu",pale,()->new AlertDialog.Builder(this).setTitle("Kare alanın kenarı")
            .setItems(new String[]{"1 metre","1,5 metre","2 metre"},(d,i)->{track.size=1000+500*i;track.invalidate();targetChanged();}).show());
        chooseMode=chip(sizes,"Mod seç",pale,()->new AlertDialog.Builder(this).setTitle("Robotun temizlik modu")
            .setItems(modes,(d,i)->confirm(Cloud.Action.MODE,i)).show());
        LinearLayout pad=row(drive);
        chip(pad,"←",ink,()->track.shift(-step,0));chip(pad,"↑",ink,()->track.shift(0,step));
        chip(pad,"↓",ink,()->track.shift(0,-step));chip(pad,"→",ink,()->track.shift(step,0));
        Button amount=chip(pad,"10 cm",pale,()->{});
        amount.setOnClickListener(v->{step=step==100?250:step==250?50:100;amount.setText(step/10+" cm");});
        label(drive,"Oklar hedefi kaydırır. Turuncu kare alan temizliği içindir. Mesafeler yaklaşık.",13,0xff496275);

        stamp=label(board,"",13,teal);
        settings=box(page,-1);settings.setVisibility(View.GONE);
        tools=box(page,-1);tools.setVisibility(View.GONE);
        mapTitle=label(tools,"",13,teal);
        local=label(tools,"",14,ink);
        metric=label(tools,"",13,ink);
        results=box(page,-1);results.setVisibility(View.GONE);
    }
    final String[] modes={"Süpürme ve silme","Yalnız süpürme","Yalnız silme"};
    void enable(Button b,boolean ok){b.setEnabled(ok);b.setAlpha(ok?1:.42f);}
    void targetChanged(){
        boolean ok=ready&&!sending&&!checking;
        boolean picked=track.selectable&&track.selected;
        enable(area,ok&&picked&&currentMode>=0);enable(go,ok&&picked);enable(chooseMode,ok);
        enable(home,ok);enable(end,ok);enable(pause,ok);
        target.setText(!track.selectable?"Aktif harita doğrulanamadı":picked?
            "Hedef seçildi   •   "+track.size/10+" × "+track.size/10+" cm":"Hedef için plana dokun veya okları kullan");
    }
    void notifyResult(String s,boolean bad){
        notice.setVisibility(View.VISIBLE);notice.setTextColor(bad?0xff9e2830:teal);notice.setText(s);
    }
    void confirm(Cloud.Action act,int value){
        if(!ready||sending||checking)return;
        int x=track.tx,y=track.ty,size=track.size;
        String text;
        switch(act){
            case GO:text="Turuncu merkeze gitme isteği gönderilecek. Rota robota ait. Bu modelde temizlemeden gidiş doğrulanmadı. Yakında kal.";break;
            case AREA:text="İşaretli "+track.size/10+" cm kenarlı kare, mevcut modla bir kez temizlensin mi?\n"+mode.getText()+"\nAlanı ve zemini kontrol et.";break;
            case MODE:text=modes[value]+" seçilsin mi? Bu seçim robotun ayarını değiştirir.";break;
            case HOME:text="Robot istasyona dönsün mü? Geçerli görev kesilebilir.";break;
            case RESUME:text="Duraklatılmış görev devam etsin mi?";break;
            default:text="Geçerli görev sonlandırılsın mı?";
        }
        new AlertDialog.Builder(this).setTitle(act.title).setMessage(text).setNegativeButton("Vazgeç",null)
            .setPositiveButton("Onayla",(d,i)->{
                if((act==Cloud.Action.AREA||act==Cloud.Action.GO)&&(x!=track.tx||y!=track.ty||size!=track.size)){
                    notifyResult("Hedef değişti. Tekrar seç.",true);return;
                }
                issue(act,value);
            }).show();
    }
    void issue(Cloud.Action act,int value){
        if(!ready||!visible||checking||sending)return;
        if((act==Cloud.Action.GO||act==Cloud.Action.AREA)&&(!track.selectable||!track.selected))return;
        final int x=track.tx,y=track.ty,size=track.size;
        final String mid=activeId;
        boolean resume=running;
        if(running)stop("Takip durdu");
        int token=++generation;
        sending=true;track.setEnabled(false);targetChanged();refresh.setEnabled(false);live.setEnabled(false);stopTest.setEnabled(false);
        notifyResult(act.title+" • Kontrol ediliyor…",false);
        final long started=android.os.SystemClock.elapsedRealtime();
        worker.execute(()->{
            try{
                cloud.command(device,act,x,y,size,value,mid,()->generation==token&&visible&&android.os.SystemClock.elapsedRealtime()-started<8000);
                ui(()->afterCommand(act,resume,null));
            }catch(Exception ex){ui(()->afterCommand(act,resume,ex));}
        });
    }
    void afterCommand(Cloud.Action act,boolean resume,Exception error){
        sending=false;track.setEnabled(true);refresh.setEnabled(true);live.setEnabled(true);stopTest.setEnabled(!tested);
        commandLog+="\n"+act.title+" · "+(error==null?"Olumlu yanıt":detail(error));
        if(commandLog.length()>1200)commandLog=commandLog.substring(commandLog.indexOf('\n',200));
        if(error==null){
            notifyResult(act.title+" • İstek kabul edildi. Robotun durumunu kontrol et.",false);
            if(act==Cloud.Action.MODE){currentMode=-1;mode.setText("Mod doğrulanıyor…");}
        }else notifyResult(act.title+" • "+Cloud.friendly(error)+" Yeniden göndermeden önce robotu kontrol et.",true);
        targetChanged();
        if(visible&&(resume||error==null))beginLive();
    }
    void resetForm(){
        hasCode=false;code.setText("");password.setText("");
        code.setVisibility(View.GONE);send.setVisibility(View.GONE);reset.setVisibility(View.GONE);
        password.setVisibility(View.VISIBLE);start.setText("Giriş yap");
        results.setVisibility(View.GONE);busy(false);status.setText("E-postanı kontrol edip yeniden giriş yap.");
    }
    void copyReport(){
        StringBuilder now=new StringBuilder();
        if(!latest.isEmpty())now.append("\nSon takip • ").append(job.getText());
        for(Map.Entry<Cloud.Read,String> item:latest.entrySet())if(item.getKey()!=Cloud.Read.JOB&&item.getKey()!=Cloud.Read.WORK)now.append("\n").append(item.getKey().label).append(" · ").append(item.getValue());
        ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Robot İz",summary+liveReport+now+stopReport+commandLog));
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
                    summary="Robot İz 0.6 • TR\n"+cloud.step+" · "+detail(e);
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
        boolean canTest=ready&&"tdb2j3".equals(device.optString("class"));
        stopTest.setVisibility(canTest?View.VISIBLE:View.GONE);
        stopTest.setEnabled(canTest&&!tested);
        if(canTest&&!tested)response.setText("İsteğe bağlı • Test için robot istasyonda ve boşta olmalı.");
        if(ready){nav.setVisibility(View.VISIBLE);showDetails(false);targetChanged();}
        live.setEnabled(ready);report.setText(ready?"Raporda ev planı, hesap bilgileri ve koordinatlar bulunmaz.":message);
    }
    void scan(){
        stop("Takip durdu");
        nav.setVisibility(View.GONE);tools.setVisibility(View.GONE);drive.setVisibility(View.GONE);
        notice.setVisibility(View.GONE);activeId="";currentMode=-1;
        latest.clear();task=work=dock="";stopTest.setVisibility(View.GONE);
        ready=false;liveReport="";summary="Robot İz 0.6 • TR";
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
                hero.setPadding(dp(14),dp(6),dp(14),dp(6));
                board.setVisibility(View.VISIBLE);settings.setVisibility(View.GONE);
                targetChanged();
                label(settings,"SON OKUNAN AYARLAR",12,teal);
                power="%"+match.battery.optInt("value");regionLabel=region;renderBattery();
                summary+=profileNote+"\nPil · %"+match.battery.optInt("value");
                job.setText("Görev okunuyor…");mode.setText("");local.setText("");stamp.setText("");
                metric.setText("Takip yalnızca bu ekran açıkken çalışır. Robotu hareket ettirmez.");
                mapTitle.setText("KONUM   /   Plan bekleniyor");live.setEnabled(false);
            });
            String mid="";
            for(Cloud.Read read:new Cloud.Read[]{Cloud.Read.DOCK,Cloud.Read.JOB,Cloud.Read.WORK,Cloud.Read.MODE,Cloud.Read.POS,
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
                    if(read==Cloud.Read.MAP)mid=Cloud.activeMap(data);
                    if(read==Cloud.Read.POS){
                        int[] pos=position(data);
                        ui(()->setPosition(pos));
                    }
                    String value=describe(read,data);
                    ui(()->{summary+="\n"+read.label+" · "+value;display(read,value);});
                }catch(Exception e){
                    ui(()->{summary+="\n"+read.label+" · "+detail(e);if(read!=Cloud.Read.WORK)display(read,Cloud.friendly(e));});
                }
            }
            ui(()->status.setText("Kat planı okunuyor…"));
            final String mapId=mid;
            Plan plan=Plan.read(cloud,device,mid);
            ui(()->{
                activeId=mapId;
                drive.setVisibility(View.VISIBLE);
                track.selectable=plan.hasMap()&&!plan.note.startsWith("Kısmi")&&!mapId.isEmpty()&&"tdb2j3".equals(device.optString("class"));
                track.setPlan(plan);summary+="\n"+plan.note;
                mapTitle.setText(plan.hasMap()?plan.note:"Konum izi · Kat planı okunamadı");
                ready=true;finishScan("Bağlı   ·   "+region+"   ·   Durum özeti");
            });
        });
    }
    void display(Cloud.Read r,String value){
        switch(r){
            case DOCK:dock=value;renderBattery();break;
            case POWER:power=value;renderBattery();break;
            case JOB:task=value;renderTask();break;
            case WORK:work=value;renderTask();break;
            case MODE:
                currentMode=Arrays.asList(modes).indexOf(value);
                if(value.equals("Süpürüp silme"))currentMode=3;
                mode.setText("Mod   ·   "+value);targetChanged();break;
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
            case POWER:return "%"+data.getInt("value");
            case JOB:return Cloud.task(data);
            case WORK:return Cloud.work(data);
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
    void renderBattery(){
        battery.setText("Pil  "+power+"   ·   "+regionLabel+"   ·   "+dock);
    }
    void renderTask(){
        String shown=Cloud.combined(task,work);
        job.setText(shown);pause.setText("Duraklatıldı".equals(shown)?"Devam et":"Duraklat");
    }
    void requestStopTest(){
        if(sending||!ready||running||checking||tested||!visible)return;
        new AlertDialog.Builder(this).setTitle("Dur komutunu sına")
            .setMessage("Yalnızca robot gözünün önünde, boşta ve istasyonda şarj oluyorsa devam et. Bir kez dur komutu gönderilecek. Yön ve temizlik komutu gönderilmez. Başarılı yanıt sürüş desteğini kanıtlamaz.")
            .setNegativeButton("Vazgeç",null)
            .setPositiveButton("Bir kez sına",(dialog,which)->testStop()).show();
    }
    void testStop(){
        if(sending||!ready||running||checking||tested||!visible)return;
        checking=true;targetChanged();int token=++generation;
        stopTest.setEnabled(false);refresh.setEnabled(false);live.setEnabled(false);
        response.setText("Boşta ve şarjda olduğu kontrol ediliyor…");
        worker.execute(()->{
            try{
                boolean sent=cloud.checkStop(device,()->token==generation&&visible);
                ui(()->finishTest(sent,sent?"Robot dur isteğine olumlu yanıt verdi. Yön desteği henüz doğrulanmadı.":
                    "Komut gönderilmedi. Robot boşta ve şarjda olmalı. İstasyona döndüğünde tekrar deneyebilirsin.",
                    sent?"Olumlu yanıt":"Önkoşul sağlanmadı"));
            }catch(Exception e){
                ui(()->finishTest(true,"Test doğrulanamadı. "+Cloud.friendly(e),detail(e)));
            }
        });
    }
    void finishTest(boolean locked,String message,String result){
        checking=false;tested=locked;targetChanged();
        stopReport="\nDur testi · "+result;
        response.setText(message);stopTest.setEnabled(!locked);
        live.setEnabled(true);refresh.setEnabled(true);
    }
    void beginLive(){
        if(!ready||sending||checking||running||!visible)return;
        running=true;int token=++generation;
        samples=changes=failures=0;delaySum=0;previous="";liveReport="";
        live.setText("Takibi durdur");refresh.setEnabled(false);stopTest.setEnabled(false);
        status.setText("Canlı konum   ·   Görev ve şarj yenileniyor");
        metric.setText("Konum bekleniyor…");poll(token);
    }
    void tick(int token,Cloud.Read read){
        if(!visible||!running||token!=generation)return;
        try{
            JSONObject data=cloud.probe(device,read);
            String value=read==Cloud.Read.WORK?Cloud.work(data):describe(read,data);
            ui(()->{
                if(token!=generation||!running)return;
                if(read==Cloud.Read.WORK){work=value;renderTask();}
                else display(read,value);
                latest.put(read,value.isEmpty()?"Veri yok":value);
            });
        }catch(Exception e){
            ui(()->{
                if(token!=generation||!running)return;
                latest.put(read,detail(e));
                if(read==Cloud.Read.WORK){work="";renderTask();}
                else if(read==Cloud.Read.JOB){task="Görev güncellenemedi";renderTask();}
                else if(read==Cloud.Read.DOCK){dock="Şarj bilinmiyor";renderBattery();}
                else if(read==Cloud.Read.MODE){currentMode=-1;mode.setText("Mod güncellenemedi");targetChanged();}
            });
        }
    }
    void poll(int token){
        if(!visible||!running||token!=generation)return;
        final int count=samples;
        worker.execute(()->{
            if(token!=generation||!running||!visible)return;
            long t=android.os.SystemClock.elapsedRealtime();
            try{
                int[] point=position(cloud.probe(device,Cloud.Read.POS));
                long ms=android.os.SystemClock.elapsedRealtime()-t;
                ui(()->{
                    if(token!=generation||!running)return;
                    failures=0;delaySum+=ms;setPosition(point);
                    long sampleTime=last;
                    timer.postDelayed(()->{
                        if(running&&token==generation&&sampleTime==last){
                            track.settle();metric.setText("Veri gecikti. Son konum gösteriliyor.");
                        }
                    },3500);
                });
                // Interleave at most one status request. Never queue a second position call.
                switch(count%12){
                    case 1:case 7:tick(token,Cloud.Read.JOB);break;
                    case 0:case 6:tick(token,Cloud.Read.WORK);break;
                    case 3:case 9:tick(token,Cloud.Read.DOCK);break;
                    case 2:tick(token,Cloud.Read.MODE);break;
                    case 10:tick(token,Cloud.Read.POWER);break;
                }
                long elapsed=android.os.SystemClock.elapsedRealtime()-t;
                ui(()->{
                    if(token==generation&&running)timer.postDelayed(()->poll(token),Math.max(220,Cloud.interval(ms)-elapsed));
                });
            }catch(Exception e){
                ui(()->{
                    if(token!=generation||!running)return;
                    track.settle();metric.setText(Cloud.friendly(e));
                    liveReport+="\nTakip · "+detail(e);
                    if(++failures>=2||e instanceof Cloud.Failure)stop("Takip durdu");
                    else timer.postDelayed(()->poll(token),4000);
                });
            }
        });
    }
    void stop(String message){
        generation++;running=false;timer.removeCallbacksAndMessages(null);
        track.settle();stopTest.setEnabled(!tested);live.setText("Canlı takibi başlat");
        refresh.setEnabled(true);
        if(ready)status.setText("Takip kapalı  ·  Son ölçüm");
        if(last!=0)stamp.setText(message+" · "+lastStamp);
    }
    protected void onStart(){super.onStart();visible=true;}
    protected void onStop(){visible=false;if(checking||sending)generation++;if(running)stop("Takip durdu");super.onStop();}
    protected void onDestroy(){timer.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
}
