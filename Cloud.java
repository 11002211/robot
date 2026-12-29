// SPDX-License-Identifier: GPL-3.0-or-later
// Android adaptation of deebot-client 18.9.0 authentication and JSON queries.
package org.robot.iz;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

class Cloud {
    final String id;
    String uid, step="Giriş";
    JSONObject auth;
    private byte[] publicKey;
    private String ticket, verification, pendingMail;
    static final class NeedCode extends Failure {
        private static final long serialVersionUID=1L;
        NeedCode(){super("E-posta doğrulaması gerekiyor");}
    }
    private static String required(JSONObject o,String field)throws Failure{
        Object v=o==null?null:o.opt(field);
        if(!(v instanceof String)||((String)v).trim().isEmpty())throw new Failure("Eksik doğrulama bilgisi");
        return (String)v;
    }
    Cloud(String id){ this.id=id; }
    static class Failure extends Exception {
        private static final long serialVersionUID=1L;
        Failure(String msg){super(msg);}
    }
    static JSONObject obj(Object... pairs) throws Exception {
        JSONObject o=new JSONObject();
        for(int i=0;i<pairs.length;i+=2)o.put((String)pairs[i],pairs[i+1]);
        return o;
    }
    static TreeMap<String,String> fields(String... pairs){
        TreeMap<String,String> m=new TreeMap<>();
        for(int i=0;i<pairs.length;i+=2)m.put(pairs[i],pairs[i+1]);
        return m;
    }
    static String digest(String s)throws Exception{
        byte[] bytes=MessageDigest.getInstance("MD5").digest(s.getBytes(UTF_8));
        StringBuilder result=new StringBuilder();
        for(byte b:bytes)result.append(String.format(Locale.ROOT,"%02x",b&255));
        return result.toString();
    }
    static String query(Map<String,String> values)throws Exception{
        StringBuilder q=new StringBuilder("?");
        for(Map.Entry<String,String> e:values.entrySet()){
            if(q.length()>1)q.append('&');
            q.append(e.getKey()).append('=').append(URLEncoder.encode(e.getValue(),"UTF-8"));
        }
        return q.toString();
    }
    JSONObject request(String url,JSONObject body)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        HttpsURLConnection c=(HttpsURLConnection)URI.create(url).toURL().openConnection();
        try{
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(9000); c.setReadTimeout(11000);
            if(body!=null){
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                byte[] bytes=body.toString().getBytes(UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int status=c.getResponseCode();
            if(status!=200)throw new Failure("HTTP "+status);
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream buf=new ByteArrayOutputStream();
                byte[] block=new byte[4096];
                for(int n;(n=in.read(block))!=-1;){
                    if(buf.size()+n>1048576)throw new Failure("Yanıt çok büyük");
                    buf.write(block,0,n);
                }
                return new JSONObject(buf.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    static String number(String s){return s.matches("[0-9]{1,6}")?s:"?";}
    Object account(String endpoint,TreeMap<String,String> p)throws Exception{
        boolean global=endpoint.equals("auth");
        String now=Long.toString(System.currentTimeMillis());
        p.put("authTimespan",now);
        if(!global){p.put("requestId",digest(UUID.randomUUID().toString()));p.put("authTimeZone","GMT-8");}
        TreeMap<String,String> all=global?fields("openId","global"):
            fields("lang","EN","country","tr","deviceId",id,"appCode","global_e",
                   "appVersion","3.16.1","channel","google_play","deviceType","1");
        all.putAll(p);
        String key=global?"1520391491841":"1520391301804";
        StringBuilder sign=new StringBuilder(key);
        for(Map.Entry<String,String> e:all.entrySet())sign.append(e.getKey()).append('=').append(e.getValue());
        sign.append(global?"77ef58ce3afbe337da74aa8c5ab963a9":"6c319b2a5cd3e66e39159c2e28f2fce9");
        p.put("authSign",digest(sign.toString()));p.put("authAppkey",key);
        boolean v2=endpoint.equals("user/login2")||endpoint.equals("user/loginByRiskVerify");
        String url=global?"https://gl-tr-openapi.ecovacs.com/v1/global/auth/getAuthCode":
            "https://gl-tr-api.ecovacs.com/"+(v2?"v2":"v1")+"/private/tr/EN/"+id+"/global_e/3.16.1/google_play/1/"+endpoint;
        JSONObject r=request(url+query(p),null);
        String code=number(r.optString("code"));
        if(!code.equals("0000"))throw new Failure("ECOVACS "+code);
        return r.opt("data");
    }
    String encrypted(String value)throws Exception{
        if(publicKey==null)publicKey=loadKey();
        return Base64.getEncoder().encodeToString(Envelope.wrap(publicKey,value.getBytes(UTF_8)));
    }
    byte[] loadKey()throws Exception{
        step="Doğrulama anahtarı";
        JSONArray config=(JSONArray)account("common/getConfig",fields("keys","PUBLIC.KEY.CONFIG"));
        for(int i=0;i<config.length();i++){
            JSONObject item=config.getJSONObject(i);
            if(!"PUBLIC.KEY.CONFIG".equals(item.optString("key")))continue;
            String key=new JSONObject(item.getString("value")).getString("publicKey");
            return Base64.getDecoder().decode(key);
        }
        throw new Failure("Anahtar bulunamadı");
    }
    void send(String email)throws Exception{
        if(ticket==null||!email.equals(pendingMail))throw new Failure("Yeniden giriş yap");
        String enc=encrypted(email);step="Kod isteği";
        JSONObject reply=(JSONObject)account("user/sendEmailVerifyCode",fields("encryptEmail",enc,
            "verifyType","EMAIL_LOGIN_RISK_CHECK","supportChar","N","isForce","N"));
        verification=required(reply,"verifyId");
    }
    private String accountUid, accountToken;
    String region="EU";
    private void switchPortal(String target)throws Exception{
        if(!target.equals("EU")&&!target.equals("AS"))throw new Failure("Bölge bilinmiyor");
        region=target;auth=null;
        openPortal();
    }
    JSONObject portal(String path,JSONObject body)throws Exception{
        if(auth!=null)body.put("auth",auth);
        String base=region.equals("EU")?"https://portal-eu.ecouser.net/api/":"https://portal-as.ecouser.net/api/";
        return request(base+path,body);
    }
    void login(String email,String pass,String code)throws Exception{
        auth=null;step="Giriş";
        JSONObject info;
        if(code.isEmpty()){
            ticket=verification=pendingMail=null;
            String user=encrypted(email), secret=encrypted(pass);
            step="Giriş v2";
            info=(JSONObject)account("user/login2",fields("encryptAccount",user,"encryptPwd",secret));
            String result=required(info,"loginResult");
            if("HIGH_RISK".equals(result)){
                ticket=required(info,"riskTicket");
                pendingMail=email;
                throw new NeedCode();
            }
            if(!"SUCCESS".equals(result))throw new Failure("Giriş kabul edilmedi");
        }else{
            step="Kod kontrolü";
            if(ticket==null||!email.equals(pendingMail)||verification==null)throw new Failure("Önce kod iste");
            info=(JSONObject)account("user/loginByRiskVerify",fields("encryptEmail",encrypted(email),
                "riskTicket",ticket,"verifyId",verification,"verifyCode",code.trim()));
        }
        ticket=verification=pendingMail=null;
        step="Oturum";accountUid=info.getString("uid");accountToken=info.getString("accessToken");
        switchPortal("EU");
    }
    private void openPortal()throws Exception{
        uid=accountUid;
        JSONObject authReply=(JSONObject)account("auth",fields("uid",uid,"accessToken",accountToken,"bizType","ECOVACS_IOT","deviceId",id));
        step="Robot servisi";
        JSONObject r=portal("users/user.do",obj("edition","ECOGLOBLE","userId",uid,"token",authReply.getString("authCode"),
            "realm","ecouser.net","resource",id,"org","ECOWW","last","","country","TR","todo","loginByItToken"));
        uid=r.getString("userId");
        auth=obj("with","users","userid",uid,"realm","ecouser.net","resource",id,"token",r.getString("token"));
    }
    List<JSONObject> refresh()throws Exception{
        if(auth==null)switchPortal("EU");
        return list();
    }
    List<JSONObject> list()throws Exception{
        step="Cihaz listesi";
        LinkedHashMap<String,JSONObject> found=new LinkedHashMap<>();
        Exception last=null; boolean ok=false;
        for(boolean global:new boolean[]{true,false}){
            try{
                JSONArray devices=portal(global?"appsvr/app.do":"users/user.do",
                    obj("userid",uid,"todo",global?"GetGlobalDeviceList":"GetDeviceList")).getJSONArray("devices");
                ok=true;
                for(int i=0;i<devices.length();i++){
                    JSONObject d=devices.getJSONObject(i);
                    if(!valid(d,"class")||!valid(d,"resource")||!valid(d,"did"))continue;
                    String key=new JSONArray().put(d.getString("did")).put(d.getString("class")).put(d.getString("resource")).toString();
                    JSONObject old=found.get(key);
                    d.put("_src",global?"G":"L");
                    if(old==null)found.put(key,d);
                    else{
                        old.put("_src","G+L");
                        if(d.has("status"))old.put("status",d.get("status"));
                        if(!old.has("service")&&d.has("service"))old.put("service",d.get("service"));
                    }
                }
            }catch(Exception e){last=e;}
        }
        if(!ok)throw last;
        return new ArrayList<>(found.values());
    }
    static boolean valid(JSONObject d,String key){
        return d.opt(key) instanceof String&&!d.optString(key).trim().isEmpty();
    }
    static String title(JSONObject d){
        String name=d.optString("deviceName","").trim();
        return name.isEmpty()?d.optString("nick","").trim():name;
    }
    static String hint(JSONObject d){
        JSONObject service=d.optJSONObject("service");
        if(service!=null)for(String key:new String[]{"mqs","jmq"}){
            String host=service.optString(key).toLowerCase(Locale.ROOT);
            for(String zone:new String[]{"eu","as","tr","na","ww","ru"})
                if(host.contains("dc-"+zone+".")||host.contains("ngiot-"+zone+"."))return zone.toUpperCase(Locale.ROOT);
        }
        return "?";
    }
    static String state(JSONObject d){
        int flag=d.optInt("status",-1);
        return flag==1?"açık":flag==0?"kapalı":"?";
    }
    static final class Match {
        JSONObject device, battery;
        final StringBuilder report=new StringBuilder();
    }
    static boolean related(JSONObject d,JSONObject selected){
        return (selected==d ||
            selected.optString("did").equals(d.optString("did")) ||
            (!title(selected).isEmpty()&&title(selected).equalsIgnoreCase(title(d))));
    }
    Match resolve(List<JSONObject> devices,JSONObject selected)throws Exception{
        Match m=new Match();
        String first=region;
        Set<String> ids=new HashSet<>();
        for(JSONObject d:devices)if(related(d,selected))ids.add(d.getString("did"));
        for(int round=0;round<2;round++){
            if(round==1){
                try{
                    switchPortal(first.equals("AS")?"EU":"AS");
                    devices=list();
                }catch(Exception e){
                    m.report.append("\n").append(region).append(" · Bölge oturumu veya liste alınamadı");
                    break;
                }
            }
            List<JSONObject> candidates=new ArrayList<>();
            for(JSONObject d:devices)if(ids.contains(d.getString("did"))||related(d,selected))candidates.add(d);
            candidates.sort(Comparator.comparingInt((JSONObject d)->d.optInt("status",0)==1?0:1));
            m.report.append("\n").append(region).append(" · ").append(candidates.size()).append(" kayıt");
            boolean offline=candidates.isEmpty();
            int i=0;
            for(JSONObject d:candidates){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                if(i>=6)break;
                m.report.append("\n#").append(++i).append(" ").append(d.optString("_src"))
                    .append(" · ").append(state(d)).append(" · yön ").append(hint(d)).append(" · ");
                try{
                    JSONObject battery=probe(d,Read.POWER);
                    int value=battery.getInt("value");
                    if(value<0||value>100)throw new Failure("Pil verisi geçersiz");
                    m.battery=battery;m.device=d;m.report.append("yanıt ✓");
                    return m;
                }catch(Failure e){
                    m.report.append(e.getMessage());
                    if("Servis 4200".equals(e.getMessage()))offline=true;
                }catch(IOException e){m.report.append("Ağ hatası");}
                catch(JSONException e){m.report.append("Yanıt biçimi");}
            }
            if(!offline)break;
        }
        return m;
    }
    static String friendly(Exception e){
        if(e instanceof java.net.SocketTimeoutException)return "Yanıt gecikti. Bağlantını kontrol edip tekrar dene.";
        if(e instanceof javax.net.ssl.SSLException)return "Güvenli bağlantı kurulamadı. Telefonun tarih ve saatini kontrol et.";
        if(e instanceof IOException)return "Bağlantı kesildi. İnterneti kontrol edip tekrar dene.";
        if(e instanceof GeneralSecurityException)return "Güvenli giriş hazırlanamadı. Uygulamayı yeniden aç.";
        if(!(e instanceof Failure))return "Yanıt okunamadı. Tekrar dene. Sürerse teknik raporu paylaş.";
        String msg=e.getMessage();
        switch(msg){
            case "ECOVACS 1005":case "ECOVACS 1010":
                return "E-posta veya şifre kabul edilmedi. Yazımı kontrol et. Gerekirse ECOVACS HOME’dan şifreni yenile.";
            case "ECOVACS 1012":return "Doğrulama kodu geçersiz. Son gelen kodu gir veya yeni kod iste.";
            case "ECOVACS 1013":return "Ek doğrulama gerekiyor. ECOVACS HOME’da hesabını kontrol et ve yeniden giriş yap.";
            case "ECOVACS 0003":return "ECOVACS bu isteği kabul etmedi. Bilgilerini kontrol et ve yeniden giriş yap.";
            case "Servis 4200":return "Robota ulaşılamıyor. ECOVACS HOME’da çevrimiçi olduğunu kontrol et ve yenile.";
            case "HTTP 401":case "HTTP 403":return "Erişim reddedildi. Hesabını kontrol edip yeniden giriş yap.";
            case "HTTP 429":return "Çok sık istek gönderildi. Bir süre bekleyip tekrar dene.";
            case "Giriş kabul edilmedi":return "Giriş reddedildi. E-posta ve şifreni ECOVACS HOME’da kontrol et.";
            case "Uygun cihaz bulunamadı":return "Bu hesapta robot bulunamadı. Türkiye bölgesindeki ana hesabınla giriş yap.";
            default:
                if(msg.startsWith("HTTP ")||msg.startsWith("ECOVACS "))return "ECOVACS isteği tamamlayamadı. Biraz bekle ve tekrar dene.";
                if(msg.startsWith("Servis ")||msg.startsWith("Robot "))return "Robot yanıt vermedi. Yenile. Bu özellik desteklenmiyor olabilir.";
                return msg;
        }
    }
    static String setting(Read read,JSONObject data)throws Exception{
        switch(read){
            case MODE:
                int mode=data.getInt("mode");
                String[] modes={"Süpürme ve silme","Yalnız süpürme","Yalnız silme","Süpürüp silme"};
                return mode>=0&&mode<modes.length?modes[mode]:"Tanımlanmamış mod";
            case FAN:
                switch(data.getInt("speed")){
                    case 1000:return "Sessiz";case 0:return "Standart";case 1:return "Güçlü";case 2:return "Maksimum";default:return "Özel seviye";
                }
            case WATER:
                if(data.has("customAmount"))return "Özel · "+data.getInt("customAmount");
                int level=data.getInt("amount");
                return level>=1&&level<=4?new String[]{"Düşük","Orta","Yüksek","Çok yüksek"}[level-1]:"Özel seviye";
            case LOCK:
                int on=data.getInt("on");return on==1?"Açık":on==0?"Kapalı":"Bilinmiyor";
            default:throw new Failure("Ayar tanınmadı");
        }
    }
    enum Read {
        POWER("Pil","getBattery"), DOCK("Şarj","getChargeState"), JOB("Görev","getCleanInfo_V2"),
        LEGACY("Görev","getCleanInfo"), MAP("Haritalar","getCachedMapInfo"), POS("Konum","getPos"),
        MODE("Temizlik modu","getWorkMode"), FAN("Emiş","getSpeed"), WATER("Su akışı","getWaterInfo"),
        LOCK("Çocuk kilidi","getChildLock"), PLAN("Kat planı","getMapInfo_V2"),
        WORK("Çalışma","getWorkState"), MAJOR("Harita dizini","getMajorMap"), TILE("Harita parçası","getMinorMap");
        final String label,cmd;
        Read(String l,String c){label=l;cmd=c;}
    }
    JSONObject probe(JSONObject d,Read read)throws Exception{
        return probe(d,read,"",0);
    }
    JSONObject probe(JSONObject d,Read read,String mid,int index)throws Exception{
        Objects.requireNonNull(read);
        return exchange(d,read,mid,index,null,null);
    }
    static String task(JSONObject d){
        JSONObject clean=d.optJSONObject("cleanState");
        String motion=clean==null?"":clean.optString("motionState");
        if("alert".equals(d.optString("trigger")))return "Robot uyarısı";
        if("pause".equals(motion))return "Duraklatıldı";
        if("goCharging".equals(motion))return "İstasyona dönüyor";
        if("working".equals(motion))return "Temizliyor";
        switch(d.optString("state")){
            case "idle":return "Boşta";
            case "washing":return "Yıkama";
            case "clean":case "cleaning":return "Temizliyor";
            case "pause":case "paused":return "Duraklatıldı";
            case "returning":case "goCharging":return "İstasyona dönüyor";
            default:return "Görev tanınmadı";
        }
    }
    static String work(JSONObject d){
        JSONObject bot=d.optJSONObject("robotState"),station=d.optJSONObject("stationState");
        switch(station==null?"":station.optString("state")){
            case "goEmptying":case "goCharging":return "İstasyona dönüyor";
            case "washing":return "Paspas yıkanıyor";
            case "drying":return "Paspas kurutuluyor";
            case "emptying":return "Hazne boşaltılıyor";
        }
        if(bot==null)return "";
        switch(bot.optString("state")){
            case "cleaning":return "Temizliyor";
            case "idle":return "Boşta";
            case "pause":case "paused":return "Duraklatıldı";
            default:return "";
        }
    }
    static int interval(long latency){
        return (int)Math.min(3000,Math.max(850,latency*2));
    }
    static float turn(float a,float b){
        return (float)Math.IEEEremainder(b-a,360.0);
    }
    enum Action {
        GO("Hedefe git","clean_V2"), AREA("Alanı temizle","clean_V2"),
        PAUSE("Duraklat","clean_V2"), RESUME("Devam et","clean_V2"),
        END("Görevi bitir","clean_V2"), HOME("İstasyona dön","charge"),
        MODE("Modu değiştir","setWorkMode"), HALT("Dur","move");
        final String title,cmd;
        Action(String title,String cmd){this.title=title;this.cmd=cmd;}
    }
    static String combined(String job,String work){
        if(job.equals("Duraklatıldı")||job.equals("Robot uyarısı"))return job;
        if(work.equals("İstasyona dönüyor")||(!work.isEmpty()&&!work.equals("Boşta")&&
            (job.equals("Boşta")||job.equals("Görev tanınmadı"))))return work;
        return job;
    }
    static JSONObject args(Action action,int x,int y,int size,int mode)throws Exception{
        switch(action){
            case HOME:return obj("act","go");
            case MODE:
                if(mode<0||mode>2)throw new Failure("Geçersiz temizlik modu.");
                return obj("mode",mode);
            case HALT:return obj("act","stop");
            case GO:case AREA:
                if(x < -20000||x>20000||y < -20000||y>20000)throw new Failure("Hedef harita dışında.");
                boolean area=action==Action.AREA;
                if(area&&size!=1000&&size!=1500&&size!=2000)throw new Failure("Alan boyutu geçersiz.");
                int h=area?size/2:0;
                if(Math.abs(x)+h>20000||Math.abs(y)+h>20000)throw new Failure("Alan sınır dışında.");
                String coords=area?(x-h)+","+(y-h)+","+(x+h)+","+(y+h):x+","+y;
                return obj("act","start","mode","","router","plan","content",
                    obj("type",area?"customArea":"mapPoint","value",coords,"count",area?1:0,"total",0,"donotClean",0));
            case PAUSE:return obj("act","pause","content",obj("type",""));
            case END:return obj("act","stop","content",obj("type",""));
            case RESUME:return obj("act","resume","content",obj());
            default:throw new Failure("İşlem desteklenmiyor.");
        }
    }
    static String activeMap(JSONObject data)throws Exception{
        JSONArray maps=data.getJSONArray("info");
        for(int i=0;i<maps.length();i++){
            JSONObject m=maps.optJSONObject(i);
            if(m!=null&&m.optInt("using",0)==1&&m.optInt("built",0)==1&&!m.isNull("mid")
                    &&!"0".equals(m.optString("mid")))return m.optString("mid");
        }
        return "";
    }
    void command(JSONObject d,Action act,int x,int y,int size,int mode,String mid,
                 java.util.function.BooleanSupplier active)throws Exception{
        if(!"tdb2j3".equals(d.optString("class"))||act==Action.HALT)throw new Failure("Model desteklenmiyor.");
        JSONObject data=args(act,x,y,size,mode);
        if(act==Action.GO||act==Action.AREA||act==Action.MODE||act==Action.RESUME){
            if(act==Action.GO||act==Action.AREA){
                if(mid.isEmpty()||!mid.equals(activeMap(probe(d,Read.MAP))))throw new Failure("Harita değişti. Yenile ve hedefi tekrar seç.");
                if(act==Action.AREA&&probe(d,Read.MODE).optInt("mode",-1)!=mode)
                    throw new Failure("Temizlik modu değişti. Durumu yenile.");
            }
            String state=task(probe(d,Read.JOB));
            String station=work(probe(d,Read.WORK));
            if(act==Action.RESUME){
                if(!state.equals("Duraklatıldı")&&!station.equals("Duraklatıldı"))throw new Failure("Duraklatılmış görev bulunamadı.");
            }else if(!"Boşta".equals(state)||!"Boşta".equals(station))
                throw new Failure("Robot boşta görünmüyor. Görevin bitmesini bekle veya durumu yenile.");
        }
        if(!active.getAsBoolean()||Thread.currentThread().isInterrupted())throw new Failure("İşlem iptal edildi.");
        exchange(d,null,"",0,act,data);
    }
    boolean checkStop(JSONObject d,java.util.function.BooleanSupplier active)throws Exception{
        if(!active.getAsBoolean()||!"tdb2j3".equals(d.optString("class")))return false;
        if(!"Boşta".equals(task(probe(d,Read.JOB))))return false;
        if(!active.getAsBoolean()||probe(d,Read.DOCK).optInt("isCharging",-1)!=1)return false;
        if(!active.getAsBoolean()||Thread.currentThread().isInterrupted())return false;
        exchange(d,null,"",0,Action.HALT,obj("act","stop"));
        return true;
    }
    private JSONObject exchange(JSONObject d,Read read,String mid,int index,Action action,JSONObject args)throws Exception{
        String model=d.getString("class"),did=d.getString("did");
        String q=query(fields("mid",model,"did",did,"td","q","u",uid,"cv","1.67.3","t","a","av","1.3.1"));
        JSONObject payload=obj("header",obj("pri","1","ts",System.currentTimeMillis()/1000.0,"tzm",480,"ver","0.0.50"));
        if(read==Read.POS)payload.put("body",obj("data",new JSONArray().put("chargePos").put("deebotPos")));
        if(read==Read.PLAN)payload.put("body",obj("data",obj("mid",mid,"type","0")));
        if(read==Read.TILE)payload.put("body",obj("data",obj("mid",mid,"type","ol","pieceIndex",index)));
        if(read==null)payload.put("body",obj("data",args));
        JSONObject r=portal("iot/devmanager.do"+q,obj("cmdName",read==null?action.cmd:read.cmd,"payload",payload,"payloadType","j","td","q",
            "toId",did,"toType",model,"toRes",d.getString("resource")));
        if(!"ok".equals(r.optString("ret")))throw new Failure("Servis "+number(r.optString("errno")));
        JSONObject resp=r.has("resp")?new JSONObject(r.get("resp").toString()):r;
        JSONObject b=resp.getJSONObject("body");
        if(b.optInt("code",0)!=0)throw new Failure("Robot "+number(b.optString("code")));
        if(read==null){
            if(b.optInt("code",-1)!=0)throw new Failure("Robot komutu doğrulamadı. Durumunu kontrol et.");
            return b;
        }
        return b.getJSONObject("data");
    }
}
