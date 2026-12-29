// SPDX-License-Identifier: GPL-3.0-or-later
package org.robot.iz;
import android.view.View;
import android.content.Context;
import android.graphics.*;
import java.util.ArrayList;

final class Track extends View {
    final float unit;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final ArrayList<float[]> trail=new ArrayList<>();
    final RectF bounds=new RectF();
    final int[] palette={0xffc8e8e4,0xffc4dafa,0xffffe1ac,0xffdad3f6,0xffb8dfef};
    Bitmap base;
    boolean fresh;
    float angle,displayX,displayY,displayAngle;
    android.animation.ValueAnimator animator;
    void settle(){
        if(animator!=null)animator.cancel();
        if(!trail.isEmpty()){
            float[] end=trail.get(trail.size()-1);displayX=end[0];displayY=end[1];displayAngle=angle;
        }
        fresh=false;invalidate();
    }
    Track(Context c){super(c);unit=getResources().getDisplayMetrics().density;setBackgroundColor(0xfff0f6f9);}
    void expand(float x,float y){
        if(bounds.isEmpty())bounds.set(x-1,y-1,x+1,y+1);
        else bounds.union(x,y);
    }
    void reset(){
        settle();trail.clear();bounds.setEmpty();base=null;fresh=false;invalidate();
    }
    void setPlan(Plan plan){
        if(!plan.hasMap())return;
        for(Plan.Shape s:plan.shapes)for(float[] xy:s.pts)expand(xy[0],xy[1]);
        for(int[] cell:plan.cells)expand(cell[0],cell[1]);
        float scale=960/Math.max(bounds.width(),bounds.height());
        int w=(int)(scale*bounds.width()+8),h=(int)(scale*bounds.height()+8);
        base=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(base);
        p.setStyle(Paint.Style.FILL);p.setAntiAlias(false);
        for(int[] cell:plan.cells){
            float x=(cell[0]-bounds.left)*scale+4,y=(cell[1]-bounds.top)*scale+4;
            float r=25*scale+.4f;
            p.setColor(cell[2]==2?0xff365263:palette[cell[2]%palette.length]);
            c.drawRect(x-r,y-r,x+r,y+r,p);
        }
        p.setAntiAlias(true);
        int i=0;
        for(int pass=0;pass<2;pass++)for(Plan.Shape s:plan.shapes){
            if((pass==0)!=s.room)continue;
            Path path=new Path();boolean first=true;
            for(float[] pt:s.pts){
                float x=(pt[0]-bounds.left)*scale+4,y=(pt[1]-bounds.top)*scale+4;
                if(first||pt[2]==0)path.moveTo(x,y);else path.lineTo(x,y);first=false;
            }
            if(s.room){
                path.close();p.setColor(palette[i++%palette.length]);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);
            }
            p.setStyle(Paint.Style.STROKE);p.setColor(s.room?0xff8da6b5:0xff324e62);p.setStrokeWidth(s.room?2:5);
            c.drawPath(path,p);
        }
        bounds.inset(-4/scale,-4/scale);
        invalidate();
    }
    void position(int x,int y,float a){
        if(animator!=null)animator.cancel();
        final float sx=displayX,sy=displayY,sa=displayAngle;
        boolean transition=fresh&&!trail.isEmpty()&&Math.hypot(x-sx,-y-sy)<1300;
        if(!trail.isEmpty()){
            float[] end=trail.get(trail.size()-1);
            if(end[0]==x&&end[1]==-y&&angle==a){fresh=true;displayX=x;displayY=-y;displayAngle=a;invalidate();return;}
        }
        trail.add(new float[]{x,-(float)y,transition?1:0});
        if(trail.size()>300)trail.remove(0);
        angle=a;fresh=true;
        if(!transition){displayX=x;displayY=-y;displayAngle=a;invalidate();return;}
        animator=android.animation.ValueAnimator.ofFloat(0,1);
        animator.setDuration(650);
        animator.setInterpolator(new android.view.animation.LinearInterpolator());
        animator.addUpdateListener(v->{
            float f=(float)v.getAnimatedValue();
            displayX=sx+(x-sx)*f;displayY=sy+(-y-sy)*f;
            displayAngle=Float.isNaN(sa)?a:sa+Cloud.turn(sa,a)*f;
            invalidate();
        });
        animator.start();
    }
    protected void onDraw(Canvas c){
        super.onDraw(c);
        int w=getWidth(),h=getHeight();
        p.setColor(0xffdfebef);p.setStrokeWidth(unit*.65f);
        for(float x=w/2f% (24*unit);x<w;x+=24*unit)c.drawLine(x,0,x,h,p);
        for(float y=h/2f% (24*unit);y<h;y+=24*unit)c.drawLine(0,y,w,y,p);
        RectF all=new RectF(bounds);
        for(float[] pt:trail)all.union(pt[0]-100,pt[1]-100,pt[0]+100,pt[1]+100);
        float scale=Math.min((w-48*unit)/Math.max(1500,all.width()),(h-48*unit)/Math.max(1500,all.height()));
        c.translate(w/2f-all.centerX()*scale,h/2f-all.centerY()*scale);
        if(base!=null)c.drawBitmap(base,null,new RectF(bounds.left*scale,bounds.top*scale,bounds.right*scale,bounds.bottom*scale),null);
        if(trail.isEmpty())return;
        p.setStrokeWidth(3*unit);p.setColor(0xff00867b);p.setStyle(Paint.Style.STROKE);
        Path path=new Path();float x=0,y=0;
        for(int i=0;i<trail.size();i++){
            float[] pt=trail.get(i);x=pt[0]*scale;y=pt[1]*scale;
            if(i==trail.size()-1){x=displayX*scale;y=displayY*scale;}
            if(i==0||pt[2]==0)path.moveTo(x,y);else path.lineTo(x,y);
        }
        c.drawPath(path,p);c.translate(x,y);c.scale(unit,unit);
        p.setStyle(Paint.Style.FILL);p.setColor(0x302361db);c.drawCircle(0,0,20,p);
        p.setColor(-1);c.drawCircle(0,0,14,p);p.setColor(fresh?0xff205adc:0xff647488);c.drawCircle(0,0,11,p);
        p.setColor(-1);
        if(Float.isNaN(displayAngle)){c.drawCircle(0,0,3,p);return;}
        c.rotate(-displayAngle);path.reset();path.moveTo(8,0);path.lineTo(-5,-6);path.lineTo(-2,0);path.lineTo(-5,6);path.close();c.drawPath(path,p);
    }
}
