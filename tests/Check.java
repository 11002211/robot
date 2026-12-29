package org.robot.iz;
import org.json.*;
import java.util.*;
class Check extends Cloud {
    Check(){super("00000000000000000000000000000000");}
    boolean offline,verify,pair,euOnline;
    int tries;
    JSONObject request(String url,JSONObject body)throws Exception{
        if(url.contains("/common/getConfig?")){
            java.security.KeyPairGenerator g=java.security.KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            String key=Base64.getEncoder().encodeToString(g.generateKeyPair().getPublic().getEncoded());
            return obj("code","0000","data",new JSONArray().put(obj("key","PUBLIC.KEY.CONFIG","value",obj("publicKey",key).toString())));
        }
        if(url.contains("/user/login2?")){
            assert url.contains("/v2/private/") && url.contains("encryptPwd=") && url.contains("encryptAccount=");
            assert !url.contains("demoPassword") && !url.contains("example.org") && url.contains("authSign=");
            return obj("code","0000","data",verify?obj("loginResult","HIGH_RISK","riskTicket","test-ticket"):
                obj("loginResult","SUCCESS","uid","user","accessToken","demo"));
        }
        if(url.contains("/user/sendEmailVerifyCode?")){
            assert url.contains("/v1/private/") && url.contains("verifyType=EMAIL_LOGIN_RISK_CHECK");
            assert url.contains("encryptEmail=") && !url.contains("example.org");
            if(offline)return obj("code","0003");
            return obj("code","0000","data",obj("verifyId","test-id"));
        }
        if(url.contains("/user/loginByRiskVerify?")){
            assert url.contains("/v2/private/") && url.contains("riskTicket=test-ticket") && url.contains("verifyId=test-id");
            if(!url.contains("verifyCode=123456"))return obj("code","1012");
            return obj("code","0000","data",obj("uid","user","accessToken","demo"));
        }
        if(url.contains("/auth/getAuthCode?"))return obj("code","0000","data",obj("authCode","ticket"));
        boolean eu=url.startsWith("https://portal-eu.ecouser.net/api/");
        assert eu||url.startsWith("https://portal-as.ecouser.net/api/");
        if("loginByItToken".equals(body.optString("todo")))return obj("userId","user","token","session");
        assert body.getJSONObject("auth").getString("token").equals("session");
        if(pair&&body.has("todo")){
            JSONArray records=new JSONArray();
            for(String did:new String[]{"one","two"})records.put(obj("did",did,"class","test","resource",eu?"fresh":"old",
                "deviceName","T50S","status",eu&&did.equals("two")?1:0,"service",obj("mqs","api-ngiot.dc-eu.ww.ecouser.net")));
            return obj("devices",records);
        }
        if(body.has("todo"))return obj("devices",new JSONArray().put(obj("did","demo","resource","test","class","test")));
        assert Arrays.asList("getBattery","getChargeState","getPos","getCleanInfo","getCleanInfo_V2","getCachedMapInfo","getWorkMode","getSpeed","getWaterInfo","getChildLock","getMapInfo_V2","getMajorMap","getMinorMap","getWorkState").contains(body.getString("cmdName"));
        if(pair){
            tries++;
            assert body.getString("cmdName").equals("getBattery");
            assert body.getString("toRes").equals(eu?"fresh":"old");
            offline=!eu||!euOnline||!body.getString("toId").equals("two");
        }
        if(offline)return obj("ret","fail","errno",4200);
        return obj("ret","ok","resp",obj("body",obj("code",0,"data",obj("value",84))));
    }
    static class StopFixture extends Cloud {
        boolean idle, charging, missing;
        int commands;
        StopFixture(){super("test");uid="demo";}
        JSONObject request(String url,JSONObject body)throws Exception{
            String name=body.getString("cmdName");
            JSONObject data;
            if(name.equals("getCleanInfo_V2"))data=obj("state",idle?"idle":"clean");
            else if(name.equals("getChargeState"))data=obj("isCharging",charging?1:0);
            else {
                assert "move".equals(name);
                JSONObject args=body.getJSONObject("payload").getJSONObject("body").getJSONObject("data");
                assert args.length()==1 && args.getString("act").equals("stop");
                commands++;
                return obj("ret","ok","resp",obj("body",missing?obj():obj("code",0)));
            }
            return obj("ret","ok","resp",obj("body",obj("code",0,"data",data)));
        }
    }
    static class Controls extends Cloud {
        String state="idle",taskState="idle",map="original",command;
        int writes;
        JSONObject sent;
        Controls(){super("demo");uid="user";}
        JSONObject request(String url,JSONObject body)throws Exception{
            String name=body.getString("cmdName");
            JSONObject value;
            switch(name){
                case "getCleanInfo_V2":value=obj("state",taskState);break;
                case "getWorkState":value=obj("robotState",obj("state",state));break;
                case "getWorkMode":value=obj("mode",1);break;
                case "getCachedMapInfo":value=obj("info",new JSONArray().put(obj("mid",map,"built",1,"using",1)));break;
                default:
                    assert Arrays.asList("clean_V2","setWorkMode","charge").contains(name);
                    command=name;writes++;
                    sent=body.getJSONObject("payload").getJSONObject("body").getJSONObject("data");
                    return obj("ret","ok","resp",obj("body",obj("code",0)));
            }
            return obj("ret","ok","resp",obj("body",obj("code",0,"data",value)));
        }
        void run(JSONObject d)throws Exception{
            command(d,Action.AREA,-1000,500,1500,1,"original",()->true);
            assert command.equals("clean_V2")&&sent.getJSONObject("content").getString("value").equals("-1750,-250,-250,1250");
            command(d,Action.GO,200,-100,0,0,"original",()->true);
            assert sent.getJSONObject("content").getString("type").equals("mapPoint");
            assert sent.getJSONObject("content").getString("value").equals("200,-100");
            command(d,Action.MODE,0,0,0,2,"",()->true);
            assert command.equals("setWorkMode")&&sent.getInt("mode")==2;
            state="cleaning";
            try{command(d,Action.GO,200,-100,0,0,"original",()->true);throw new AssertionError();}catch(Failure expected){}
            assert combined("Boşta",work(obj("robotState",obj("state",state)))).equals("Temizliyor");
            state="idle";
            try{command(d,Action.GO,1,2,0,0,"other",()->true);throw new AssertionError();}catch(Failure expected){}
            try{command(d,Action.AREA,0,0,500,1,"original",()->true);throw new AssertionError();}catch(Failure expected){}
            try{command(d,Action.AREA,0,0,1000,2,"original",()->true);throw new AssertionError();}catch(Failure expected){}
            try{command(d,Action.GO,0,0,0,0,"original",()->false);throw new AssertionError();}catch(Failure expected){}
            try{command(d,Action.RESUME,0,0,0,0,"",()->true);throw new AssertionError();}catch(Failure expected){}
            assert writes==3;
            for(Action a:new Action[]{Action.PAUSE,Action.RESUME,Action.END,Action.HOME}){
                taskState="pause";
                command(d,a,0,0,0,0,"",()->true);
                assert sent.getString("act").equals(a==Action.PAUSE?"pause":a==Action.RESUME?"resume":a==Action.END?"stop":"go");
            }
            assert writes==7;
            System.out.println("PASS: control payloads, map and mode checks, cancellation, busy rejection");
        }
    }
    public static void main(String[] args)throws Exception{
        Check c=new Check();
        c.login("demo@example.org","demoPassword","");
        List<JSONObject> list=c.list();assert list.size()==1;
        for(Read r:Read.values())assert c.probe(list.get(0),r).getInt("value")==84;
        c.offline=true;
        try{c.probe(list.get(0),Read.POWER);throw new AssertionError();}catch(Failure e){assert e.getMessage().endsWith("4200");}
        c.verify=true;
        String mail="demo@example.org";
        try{c.login(mail,"demoPassword","");throw new AssertionError();}catch(NeedCode expected){}
        try{c.send(mail);throw new AssertionError();}catch(Failure e){assert e.getMessage().endsWith("0003");}
        c.offline=false;
        c.send(mail);
        try{c.login(mail,"","000000");throw new AssertionError();}catch(Failure e){assert e.getMessage().endsWith("1012");}
        c.login(mail,"","123456");
        assert c.list().size()==1;
        try{c.send(mail);throw new AssertionError();}catch(Failure expected){}
        c.pair=true;
        List<JSONObject> records=c.list();
        assert records.size()==2;
        Match failed=c.resolve(records,records.get(0));
        assert failed.device==null && c.tries==4;
        assert failed.report.toString().contains("4200") && !failed.report.toString().contains("one");
        c.euOnline=true;c.tries=0;
        c.verify=false;
        c.login(mail,"demoPassword","");
        Match ok=c.resolve(records,records.get(0));
        assert c.tries==1 && "EU".equals(c.region) && "two".equals(ok.device.getString("did"));
        assert ok.battery.getInt("value")==84;
        c.resolve(c.refresh(),ok.device);
        assert c.tries==2;
        assert friendly(new Failure("ECOVACS 1005")).contains("şifre");
        assert friendly(new Failure("ECOVACS 1012")).contains("kod");
        assert !friendly(new Failure("Servis 4200")).contains("4200");
        assert setting(Read.MODE,obj("mode",3)).equals("Süpürüp silme");
        assert setting(Read.LOCK,obj("on",1)).equals("Açık");
        assert interval(220)==850 && interval(650)==1300 && interval(4900)==3000;
        assert turn(355,5)==10 && turn(5,355)==-10;
        assert task(obj("state","idle","cleanState",obj("motionState","working"))).equals("Temizliyor");
        assert work(obj("robotState",obj("state","cleaning"))).equals("Temizliyor");
        assert work(obj("stationState",obj("state","goCharging"))).equals("İstasyona dönüyor");
        StopFixture f=new StopFixture();
        JSONObject d=obj("class","tdb2j3","resource","test","did","test");
        new Controls().run(d);
        assert !f.checkStop(d,()->true);
        f.idle=true;
        assert !f.checkStop(d,()->true);
        f.charging=true;
        assert !f.checkStop(d,()->false);
        assert !f.checkStop(obj("class","other"),()->true);
        assert f.commands==0;
        assert f.checkStop(d,()->true) && f.commands==1;
        f.missing=true;
        try{f.checkStop(d,()->true);throw new AssertionError();}catch(Failure expected){}
        System.out.println("PASS: login2, verification, resend error, code retry, query allowlist, offline");
    }
}
