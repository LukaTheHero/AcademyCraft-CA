package dev.canalpa.academy;

import com.mojang.blaze3d.systems.RenderSystem;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import static dev.canalpa.academy.FieldClient.mc;

/** Antialiased, cached optical layers in framebuffer pixels, independent of the GUI scale. */
final class Optics {
    static final int WHITE=0xfff1fbff,ICE=0xff8adfff,BLUE=0xff44baff,MUTED=0xffa4c6de,
        LINE=0x6657bcff,DARK=0xff06182a,HOT=0xffff957c;
    static final Font BODY=load("space-grotesk"),MEDIUM=load("chakra-petch"),TITLE=load("barlow-condensed").deriveFont(java.awt.geom.AffineTransform.getShearInstance(-.13,0));
    private static Font load(String file) {
        try(var in=Optics.class.getResourceAsStream("/assets/academycraft_ca/type/"+file+".ttf")) {
            return Font.createFont(Font.TRUETYPE_FONT,in);
        } catch(Exception ex) { return new Font(Font.SANS_SERIF,Font.PLAIN,12); }
    }

    static final class Layer {
        final ResourceLocation id;
        final int width,height;
        private int w,h;
        private BufferedImage image;
        private DynamicTexture texture;
        private Object state;
        Layer(String name,int width,int height) {
            id=Protocol.id("runtime/"+name); this.width=width; this.height=height;
        }
        void release() {
            if(texture!=null) mc.getTextureManager().release(id);
            image=null; texture=null; state=null;
        }
        void show(GuiGraphics g,double x,double y,double scale,Object key,Consumer<Optics> paint) {
            int rw=Math.max(1,(int)Math.round(width*scale)),rh=Math.max(1,(int)Math.round(height*scale));
            if(texture==null || w!=rw || h!=rh) {
                release(); w=rw; h=rh;
                image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
                texture=new DynamicTexture(w,h,true);
                mc.getTextureManager().register(id,texture);
            }
            if(!key.equals(state)) {
                Graphics2D ctx=image.createGraphics();
                ctx.setComposite(AlphaComposite.Clear);
                ctx.fillRect(0,0,w,h);
                ctx.setComposite(AlphaComposite.SrcOver);
                ctx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                ctx.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                ctx.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                ctx.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
                ctx.scale(w/(double)width,h/(double)height);
                try { paint.accept(new Optics(ctx)); } finally { ctx.dispose(); }
                int[] data=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
                var pixels=texture.getPixels();
                for(int row=0,n=0;row<h;row++) for(int col=0;col<w;col++) {
                    int argb=data[n++];
                    pixels.setPixelRGBA(col,row,(argb&0xff00ff00)|((argb>>16)&255)|((argb&255)<<16));
                }
                texture.upload();
                state=key;
            }
            g.pose().pushPose();
            g.pose().scale(g.guiWidth()/(float)mc.getWindow().getWidth(),g.guiHeight()/(float)mc.getWindow().getHeight(),1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.blit(id,(int)Math.round(x),(int)Math.round(y),0f,0f,w,h,w,h);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }
    final Graphics2D g;
    Optics(Graphics2D g) {this.g=g;}
    static Color col(int c) {return new Color(c,true);}
    void round(double x,double y,double w,double h,double r,int c) {
        g.setColor(col(c));g.fill(new RoundRectangle2D.Double(x,y,w,h,r*2,r*2));
    }
    void rect(double x,double y,double w,double h,int c) {
        g.setColor(col(c));g.fill(new Rectangle2D.Double(x,y,w,h));
    }
    void wash(int x,int y,int w,int h,int a,int b) {
        g.setPaint(new GradientPaint(x,y,col(a),x+w,y+h,col(b)));g.fillRect(x,y,w,h);
    }
    void glow(double x,double y,double r,int c) {
        g.setPaint(new RadialGradientPaint((float)x,(float)y,(float)r,new float[]{0,1},new Color[]{col(c),col(c&0xffffff)}));
        g.fill(new Ellipse2D.Double(x-r,y-r,2*r,2*r));
    }
    void stroke(int c,double w) {
        g.setStroke(new BasicStroke((float)w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(col(c));
    }
    void arc(double x,double y,double r,double start,double angle,double w,int c) {
        stroke(c,w);
        g.draw(new Arc2D.Double(x-r,y-r,r*2,r*2,start,angle,Arc2D.OPEN));
    }
    void line(int c,double w,double... points) {
        stroke(c,w);
        g.draw(path(points));
    }
    Path2D path(double... p) {
        Path2D result=new Path2D.Double();
        result.moveTo(p[0],p[1]);
        for(int i=2;i<p.length;i+=2) result.lineTo(p[i],p[i+1]);
        return result;
    }
    void fill(int c,double... p) {g.setColor(col(c));g.fill(path(p));}
    void rule(int x,int y,int w) {
        rect(x,y-5,w,11,0x102785ff);rect(x,y-2,w,5,0x24438eff);
        rect(x,y,w,1.4,0xd09feaff);
    }
    float width(String s,Font f,float size) {
        return (float)f.deriveFont(size).getStringBounds(s,g.getFontRenderContext()).getWidth();
    }
    void text(String s,double x,double y,Font f,float size,int c) {
        g.setFont(f.deriveFont(size));g.setColor(col(c));g.drawString(s,(float)x,(float)y);
    }
    void right(String s,int x,int y,Font f,float size,int c) {text(s,x-width(s,f,size),y,f,size,c);}
    void mid(String s,int x,int y,Font f,float size,int c) {text(s,x-width(s,f,size)*.5,y,f,size,c);}
    void wrap(String s,int x,int y,int max,float size,int color) {
        String line="";
        for(String word:s.split(" ")) {
            if(!line.isEmpty() && width(line+" "+word,BODY,size)>max) {
                text(line,x,y,BODY,size,color); y+=size+6;line="";
            }
            line+=line.isEmpty()?word:" "+word;
        }
        if(!line.isEmpty()) text(line,x,y,BODY,size,color);
    }
    void icon(int x,int y,Skill k,int c,double scale) {
        var save=g.getTransform();
        g.translate(x,y);g.scale(scale,scale);
        int group=FieldClient.tree.discipline();
        if(group>1){
            int slot=k.ordinal();
            if(group==2){
                if(slot==3){line(c,2,-16,-10,0,-16,16,-10,12,7,0,17,-12,7,-16,-10);}
                else if(slot==4){fill(c,-14,12,0,-18,14,12,0,4);line(c,2,0,8,0,17);}
                else {
                    arc(0,0,5+(slot%3),0,360,2,c);
                    int count=2+slot%5;
                    for(int i=0;i<count;i++){
                        double t=Math.PI*2*i/count-.6;
                        line(c,2.4,9*Math.cos(t),9*Math.sin(t),17*Math.cos(t),17*Math.sin(t));
                    }
                    if(slot>4)arc(0,0,16,50,240,1.4,c);
                }
            }else if(group==3){
                arc(-9,0,9,67,226,2,c);arc(9,0,9,-113,226,2,c);
                if(slot==4){arc(0,-5,6,0,360,2,c);line(c,2,-6,-4,0,14,6,-4);}
                else if(slot==3){line(c,2,0,-9,8,-4,8,5,0,10,-8,5,-8,-4,0,-9);}
                else for(int i=0;i<slot%3+1;i++){
                    double off=(i-slot%3*.5)*8;
                    line(c,2.3,-9,off,9,off,5,off-4);line(c,2.3,9,off,5,off+4);
                }
                if(slot>=6)arc(0,0,16,20,118,1.8,c);
            }else{
                if(slot==8){arc(0,0,16,0,360,2,c);arc(0,0,9,0,360,2,c);arc(0,0,2,0,360,3,c);}
                else{
                    g.rotate((slot%4)*Math.PI/2);
                    for(int i=-1;i<=1;i++){int off=i*9;line(c,2.2,off-7,6,off,-7,off+7,6);}
                    if(slot>=4){arc(0,0,16,35,110,2,c);arc(0,0,16,215,110,2,c);}
                }
            }
            g.setTransform(save);return;
        }
        switch(k) {
            case ARC -> {
                fill(c,3,-18,-13,3,-2,3,-7,18,14,-5,2,-5,10,-18);
                line(c,1.5,-16,-4,-6,-16);line(c,1.5,15,1,6,12);
            }
            case CURRENT -> {
                line(c,2,-13,-10,-13,10,12,10,12,-10,-13,-10); line(c,3,16,-3,16,3);
                fill(c,2,-8,-6,1,0,1,-2,8,7,-2,1,-2);
            }
            case PULL -> {
                fill(c,-16,2,0,-15,16,2,0,-6); fill(c,-15,12,0,-2,15,12,0,6);
                line(c,2,-6,15,0,11,6,15);
            }
            case MOVE -> {
                line(c,2,-14,-8,0,-16,14,-8,14,8,0,16,-14,8,-14,-8,0,0,14,-8);
                line(c,2,0,0,0,16); fill(c,-8,-8,0,-13,8,-8,0,-4);
            }
            case SCAN -> {
                arc(0,0,15,65,312,2,c);arc(0,0,9,78,287,2,c);
                line(c,2,0,0,11,-13);arc(0,0,2,0,360,3,c);
                arc(-8,5,2,0,360,3,c);
            }
            case BODY -> {
                arc(0,0,15,23,132,2,c);arc(0,0,15,205,132,2,c);
                line(c,2.5,-18,1,-9,1,-5,-6,0,10,5,-11,9,1,18,1);
            }
            case STRIKE -> {
                fill(c,2,-18,-10,0,-1,0,-7,14,11,-5,2,-5,9,-18);
                arc(0,11,7,205,135,2,c);line(c,2,6,9,14,5);line(c,2,-11,11,-16,7);
            }
            case RAIL -> {
                fill(c,-16,16,-3,-5,17,-16,4,3);
                line(c,2,-15,5,-6,-7,6,-14);line(c,2,-5,15,9,4,15,-6);
                arc(4,-4,3,0,360,2,DARK);
            }
            case STORM -> {
                arc(0,0,16,0,360,1.7,c);
                for(int i=-1;i<=1;i++) {
                    int d=i*9;line(c,2,d+2,-8,d-3,1,d+2,1,d-2,8);
                }
            }
        }
        g.setTransform(save);
    }
}
