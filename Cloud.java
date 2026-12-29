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
    JSONObject portal(String path,JSONObject body)throws Exception{
        if(auth!=null)body.put("auth",auth);
        return request("https://portal-as.ecouser.net/api/"+path,body);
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
        step="Oturum";uid=info.getString("uid");
        JSONObject authReply=(JSONObject)account("auth",fields("uid",uid,"accessToken",info.getString("accessToken"),"bizType","ECOVACS_IOT","deviceId",id));
        step="Robot servisi";
        JSONObject r=portal("users/user.do",obj("edition","ECOGLOBLE","userId",uid,"token",authReply.getString("authCode"),
            "realm","ecouser.net","resource",id,"org","ECOWW","last","","country","TR","todo","loginByItToken"));
        uid=r.getString("userId");
        auth=obj("with","users","userid",uid,"realm","ecouser.net","resource",id,"token",r.getString("token"));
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
                    if(d.has("class")&&d.has("resource")&&d.has("did"))found.putIfAbsent(d.getString("did"),d);
                }
            }catch(Exception e){last=e;}
        }
        if(!ok)throw last;
        return new ArrayList<>(found.values());
    }
    enum Read {
        POWER("Pil","getBattery"), DOCK("Şarj","getChargeState"), JOB("Görev","getCleanInfo_V2"),
        LEGACY("Görev","getCleanInfo"), MAP("Haritalar","getCachedMapInfo"), POS("Konum","getPos");
        final String label,cmd;
        Read(String l,String c){label=l;cmd=c;}
    }
    JSONObject probe(JSONObject d,Read read)throws Exception{
        String model=d.getString("class"),did=d.getString("did");
        String q=query(fields("mid",model,"did",did,"td","q","u",uid,"cv","1.67.3","t","a","av","1.3.1"));
        JSONObject payload=obj("header",obj("pri","1","ts",System.currentTimeMillis()/1000.0,"tzm",480,"ver","0.0.50"));
        if(read==Read.POS)payload.put("body",obj("data",new JSONArray().put("chargePos").put("deebotPos")));
        JSONObject r=portal("iot/devmanager.do"+q,obj("cmdName",read.cmd,"payload",payload,"payloadType","j","td","q",
            "toId",did,"toType",model,"toRes",d.getString("resource")));
        if(!"ok".equals(r.optString("ret")))throw new Failure("Servis "+number(r.optString("errno")));
        JSONObject resp=r.has("resp")?new JSONObject(r.get("resp").toString()):r;
        JSONObject b=resp.getJSONObject("body");
        if(b.optInt("code",0)!=0)throw new Failure("Robot "+number(b.optString("code")));
        return b.getJSONObject("data");
    }
}
