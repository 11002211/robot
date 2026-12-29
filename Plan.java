// SPDX-License-Identifier: GPL-3.0-or-later
package org.robot.iz;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;
import org.json.*;
import org.tukaani.xz.LZMAInputStream;
import com.github.luben.zstd.ZstdInputStream;

// Map formats and coordinates adapted from DeebotUniverse/client.py.
final class Plan {
    static final class Shape {
        final boolean room;
        final List<float[]> pts=new ArrayList<>();
        Shape(boolean room){this.room=room;}
    }
    final List<Shape> shapes=new ArrayList<>();
    final List<int[]> cells=new ArrayList<>();
    int points;
    String note="Plan alınamadı";
    boolean hasMap(){return !shapes.isEmpty()||!cells.isEmpty();}
    static byte[] decode(String text)throws Exception{
        byte[] src=Base64.getDecoder().decode(text);
        if(src.length<9)throw new IOException();
        InputStream stream;
        if(src[0]==40&&src[1]==(byte)181&&src[2]==47&&src[3]==(byte)253){
            stream=new ZstdInputStream(new ByteArrayInputStream(src));
        }else{
            byte[] framed=new byte[src.length+4];
            System.arraycopy(src,0,framed,0,8);
            System.arraycopy(src,8,framed,12,src.length-8);
            stream=new LZMAInputStream(new ByteArrayInputStream(framed),16384);
        }
        try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in instanceof ZstdInputStream)((ZstdInputStream)in).setLongMax(23);
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;){
                if(out.size()+n>2097152)throw new IOException();
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    void parse(JSONArray layers)throws Exception{
        for(int i=0;i<layers.length();i++){
            JSONArray layer=layers.optJSONArray(i);
            if(layer==null)continue;
            int kind=layer.optInt(0,-1);
            if(kind!=1&&kind!=2)continue;
            for(int j=1;j<layer.length();j++){
                String[] path=layer.optString(j).split(";");
                Shape shape=new Shape(kind==2);
                for(int k=1;k<path.length;k++){
                    String[] v=path[k].split(",",3);
                    if(v.length<2)continue;
                    try{
                        float x=Float.parseFloat(v[0]),y=Float.parseFloat(v[1]);
                        if(!(Math.abs(x)<200000&&Math.abs(y)<200000))continue;
                        if(++points>45000)throw new IOException();
                        shape.pts.add(new float[]{x,-y,v.length==3&&"3-1-0".equals(v[2])?0:1});
                    }catch(NumberFormatException ignored){}
                }
                if(shape.pts.size()>1)shapes.add(shape);
            }
        }
    }
    static String current(JSONArray a){
        for(int i=0;i<a.length();i++){
            JSONObject m=a.optJSONObject(i);
            if(m!=null&&m.optInt("using",0)==1&&!m.isNull("mid")&&!"0".equals(m.optString("mid")))return m.optString("mid");
        }
        return "";
    }
    static Plan read(Cloud cloud,JSONObject device,String id){
        Plan plan=new Plan();
        try{
            JSONObject d=cloud.probe(device,Cloud.Read.PLAN,id,0);
            if(!id.isEmpty()&&!id.equals(d.optString("mid",id)))throw new IOException();
            String raw=d.getString("info");
            plan.parse(new JSONArray(raw.startsWith("[")?raw:new String(decode(raw),"UTF-8")));
            if(plan.hasMap()){plan.note="Kat planı · "+plan.shapes.size()+" çizim";return plan;}
        }catch(Exception|LinkageError ignored){plan=new Plan();}
        try{
            JSONObject index=cloud.probe(device,Cloud.Read.MAJOR);
            String mid=index.getString("mid");
            if(!id.isEmpty()&&!id.equals(mid))return plan;
            String[] crc=index.getString("value").split(",");
            if(crc.length!=64)return plan;
            int total=0,done=0,attempts=0;
            for(int i=0;i<64;i++){
                if("1295764014".equals(crc[i])||"0".equals(crc[i]))continue;
                total++;
                if(attempts>=16||attempts-done>=2)continue;
                attempts++;
                try{
                    JSONObject tile=cloud.probe(device,Cloud.Read.TILE,mid,i);
                    if(tile.getInt("pieceIndex")!=i)continue;
                    byte[] data=decode(tile.getString("pieceValue"));
                    CRC32 check=new CRC32();check.update(data);
                    if(data.length!=10000||check.getValue()!=(Long.parseLong(crc[i])&0xffffffffL))continue;
                    done++;
                    for(int j=0;j<data.length;j++)if(data[j]!=0)
                        plan.cells.add(new int[]{(i/8*100+j/100-400)*50,(399-i%8*100-j%100)*50,data[j]&255});
                }catch(Exception|LinkageError ignored){}
            }
            if(plan.hasMap())plan.note=(done==total?"Kat planı":"Kısmi plan")+" · "+done+"/"+total+" parça";
        }catch(Exception ignored){}
        return plan;
    }
}
