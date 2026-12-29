package org.robot.iz;
import org.json.*;
import java.util.*;
class Check extends Cloud {
    Check(){super("00000000000000000000000000000000");}
    boolean offline,verify;
    JSONObject request(String url,JSONObject body)throws Exception{
        if(url.contains("/user/login?")){
            assert !url.contains("demoPassword") && url.contains("authSign=");
            return obj("code",verify?"1013":"0000","data",obj("uid","user","accessToken","demo"));
        }
        if(url.contains("/auth/getAuthCode?"))return obj("code","0000","data",obj("authCode","ticket"));
        assert url.startsWith("https://portal-as.ecouser.net/api/");
        if("loginByItToken".equals(body.optString("todo")))return obj("userId","user","token","session");
        assert body.getJSONObject("auth").getString("token").equals("session");
        if(body.has("todo"))return obj("devices",new JSONArray().put(obj("did","demo","resource","test","class","test")));
        assert Arrays.asList("getBattery","getChargeState","getPos","getCleanInfo","getCleanInfo_V2","getCachedMapInfo").contains(body.getString("cmdName"));
        if(offline)return obj("ret","fail","errno",4200);
        return obj("ret","ok","resp",obj("body",obj("code",0,"data",obj("value",84))));
    }
    public static void main(String[] args)throws Exception{
        Check c=new Check();
        c.login("demo@example.org","demoPassword","");
        List<JSONObject> list=c.list();assert list.size()==1;
        for(Read r:Read.values())assert c.probe(list.get(0),r).getInt("value")==84;
        c.offline=true;
        try{c.probe(list.get(0),Read.POWER);throw new AssertionError();}catch(Failure e){assert e.getMessage().endsWith("4200");}
        c.verify=true;
        try{c.login("demo@example.org","demoPassword","");throw new AssertionError();}catch(Failure e){assert e.getMessage().endsWith("1013");}
        System.out.println("PASS: login, deduplication, query allowlist, offline, verification required");
    }
}
