package org.robot.iz;
import org.json.*;
import java.util.*;
import java.io.*;
import org.tukaani.xz.*;
import com.github.luben.zstd.Zstd;
class PlanCheck extends Cloud {
    String raw;
    PlanCheck(){super("example");}
    JSONObject probe(JSONObject d,Read r,String id,int index)throws Exception{
        assert r==Read.PLAN && id.equals("map");
        return obj("mid",id,"info",raw);
    }
    public static void main(String[] args)throws Exception{
        PlanCheck c=new PlanCheck();
        byte[] bytes="[[\"1\",\"a;0,0,1;70,90,3-1-0;90,1,1\"],[\"2\",\"b;0,1;2,3;4,5\"]]".getBytes("UTF-8");
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        try(LZMAOutputStream stream=new LZMAOutputStream(output,new LZMA2Options(),bytes.length)){stream.write(bytes);}
        byte[] frame=output.toByteArray();
        System.arraycopy(frame,12,frame,8,frame.length-12);
        for(byte[] packed:new byte[][]{Zstd.compress(bytes),Arrays.copyOf(frame,frame.length-4)}){
            c.raw=Base64.getEncoder().encodeToString(packed);
            Plan p=Plan.read(c,new JSONObject(),"map");
            assert p.shapes.size()==2 && p.points==6;
            assert p.shapes.get(0).pts.get(1)[1]==-90;
        }
        assert Plan.current(new JSONArray().put(obj("mid","0","using",1)).put(obj("using",1,"mid","map"))).equals("map");
        System.out.println("PASS • LZMA, Zstd, coordinates, active map");
    }
}
