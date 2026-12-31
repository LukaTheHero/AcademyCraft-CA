import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Rebuild the original medallion and pod materials with JDK 21 from the project root. */
class Mint {
    static final String ROOT="common/src/main/resources/assets/academycraft_ca/textures/";
    static Color color(int c) {return new Color(c);}
    static void save(BufferedImage im,String name) throws Exception {
        File f=new File(ROOT+name+".png");f.getParentFile().mkdirs();ImageIO.write(im,"PNG",f);
    }
    static void metal(Graphics2D g,int r,int a,int b,int c,int d) {
        g.setPaint(new LinearGradientPaint(-r,-r,r,r,new float[]{0,.24f,.49f,.65f,.88f,1},
            new Color[]{color(a),color(b),color(c),color(d),color(b),color(c)}));
        g.fillOval(-r,-r,r*2,r*2);
    }
    static void coin() throws Exception {
        BufferedImage im=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(128,128);
        metal(g,127,0x442307,0xe6b358,0x714016,0xfbdaa2);
        metal(g,124,0xfbffec,0xffdd80,0xaf6417,0xffeda8);
        metal(g,120,0xcd8335,0x825322,0xffe39a,0xc27221);
        metal(g,115,0xfef5cf,0xfed270,0xbb782a,0xf9da8a);
        metal(g,109,0x224874,0x15304b,0x071627,0x436383);
        for(int i=0;i<84;i++) {
            g.setColor(color(i%7==0?0xffffff:0xfbe5a7));g.fillRect(-1,-106,2,i%7==0?9:5);
            g.rotate(Math.PI/42);
        }
        metal(g,93,0xffdf92,0xfffacb,0x9b6025,0xe2a547);
        metal(g,89,0x604023,0x9e5814,0xffde8c,0x7b4313);
        metal(g,85,0x677983,0xf1fbff,0x859db4,0xdceaff);
        g.setColor(color(0x435974));
        for(int i=0;i<48;i++) {
            g.drawLine(0,-80,0,-48);g.rotate(Math.PI/24);
        }
        metal(g,70,0xfef4c1,0xd39b45,0xb57026,0xffcf80);
        metal(g,64,0x286a96,0x152842,0x063354,0x336ca7);
        for(int i=0;i<6;i++) {
            g.setColor(color(0x94eeff));g.fillOval(-3,-61,6,6);g.rotate(Math.PI/3);
        }
        for(int side:new int[]{-1,1}) {
            for(int k=0;k<6;k++) {
                var t=g.getTransform();
                g.rotate(side*(.53+k*.208));g.translate(0,77);g.rotate(side*.51);
                g.setColor(color(0x59462d));g.fillOval(-7,-3,15,7);
                g.setColor(color(0xffdc82));g.fillOval(-7,-4,14,6);g.setTransform(t);
            }
        }
        var bolt=new Polygon(new int[]{8,36,7,37,-25,-6,-34},new int[]{-53,-53,-10,-10,54,7,7},7);
        g.setStroke(new BasicStroke(8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(color(0x050d1c));g.draw(bolt);
        g.setStroke(new BasicStroke(4));g.setColor(color(0xfff0b4));g.draw(bolt);
        g.setPaint(new GradientPaint(-12,-42,color(0xfffcd2),28,32,color(0xff991a)));
        g.fill(bolt);
        g.setColor(color(0x402610));g.setFont(new Font("Serif",Font.BOLD,15));
        g.drawString("C   A",-19,84);
        g.dispose();save(im,"item/medallion");
    }
    static void tile(String name,int rgb,boolean lines) throws Exception {
        BufferedImage im=new BufferedImage(64,64,BufferedImage.TYPE_INT_RGB);
        Color base=color(rgb);
        for(int y=0;y<64;y++) for(int x=0;x<64;x++) {
            int relief=lines?(x%8==0?-22:x%8==1?16:0):0;
            int d=(int)(8*Math.sin(x*.045+y*.037)+5*Math.cos(y*.078))+relief;
            if(x==0 || y==0) d+=13;
            if(x==63 || y==63) d-=19;
            im.setRGB(x,y,new Color(Math.clamp(base.getRed()+d,0,255),Math.clamp(base.getGreen()+d,0,255),
                Math.clamp(base.getBlue()+d,0,255)).getRGB());
        }
        save(im,"block/"+name);
    }
    public static void main(String[] args) throws Exception {
        coin();
        tile("rim",0xe2b454,true);tile("shell",0xb6c9da,false);tile("frame",0x22374a,false);
        tile("vent",0x364858,true);tile("glass",0x134565,false);tile("light",0x34ddf8,false);
        tile("cushion",0x5285a5,false);tile("trim",0xc68551,false);tile("pad",0x102435,false);
    }
}
