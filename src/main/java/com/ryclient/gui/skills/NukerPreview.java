package com.ryclient.gui.skills;

import com.ryclient.core.Nuker;
import com.ryclient.fish.config.ModConfigSections.MeteorOptions;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import java.util.ArrayList;
import java.util.Comparator;

/** Synthetic block field. No world reads, attacks or packets. */
final class NukerPreview {
    private static final String[] TABS={"Area","Timing","Display"};
    private static final String[] TYPES={"wheat","stone","oak_log"};
    private static final String[] ORDER={"Scan order","Closest","Furthest","Top down"};
    private record Cell(int x,int y,int z,double score) {}
    private final ArrayList<Cell> cells=new ArrayList<>();
    private final int[][] top=new int[13][13], side=new int[13][13];
    private int signature, sample;
    private boolean ready,paused;
    private long epoch,frozen;
    int tab;
    private static boolean hidden;
    private static final Identifier GRID=Identifier.fromNamespaceAndPath("ryclient","nuker_preview_grid");
    private DynamicTexture texture;
    private int lastFirst=-1,lastBatch,lastColor,lastUnit;

    void release(){
        if(texture!=null){
            Minecraft.getInstance().getTextureManager().release(GRID);
            texture=null;
        }
        lastFirst=-1;
    }

    private void updateGrid(int first,int batch,int color,int unit){
        if(first==lastFirst && batch==lastBatch && color==lastColor && unit==lastUnit)return;
        if(unit!=lastUnit)release();
        int size=13*unit;
        NativeImage pixels=texture==null?new NativeImage(NativeImage.Format.RGBA,2*size,size,true):texture.getPixels();
        if(pixels==null){release();return;}
        for(int i=0;i<13;i++){java.util.Arrays.fill(top[i],0);java.util.Arrays.fill(side[i],0);}
        for(int i=first;i<cells.size();i++){
            Cell b=cells.get(i);
            int state=i<first+batch?2:1;
            top[b.x+6][b.z+6]=Math.max(top[b.x+6][b.z+6],state);
            side[b.x+6][6-b.y]=Math.max(side[b.x+6][6-b.y],state);
        }
        for(int i=0;i<2;i++){
            int[][] grid=i==0?top:side;
            for(int col=0;col<13;col++)for(int row=0;row<13;row++){
                int fill=switch(grid[col][row]){case 2->color;case 1->0xff515b78;default->0xff242938;};
                if(col==6 && row==6)fill=0xffffffff;
                pixels.fillRect(i*size+col*unit,row*unit,unit-1,unit-1,fill);
            }
        }
        if(texture==null){
            texture=new DynamicTexture(()->"RyClient break preview",pixels);
            Minecraft.getInstance().getTextureManager().register(GRID,texture);
        }else texture.upload();
        lastFirst=first;lastBatch=batch;lastColor=color;lastUnit=unit;
    }

    private void rebuild(MeteorOptions c,double reach){
        lastFirst=-1;
        cells.clear();
        boolean include=Nuker.permitted(c,"minecraft:"+TYPES[sample]);
        for(int z=-6;z<=6;z++)for(int y=-6;y<=6;y++)for(int x=-6;x<=6;x++){
            if(!include || (x==0 && z==0 && (y==0 || y==1)))continue;
            double d=x*x+z*z+(y+.5)*(y+.5);
            double dx=Math.max(0,Math.abs(x)-.5), dz=Math.max(0,Math.abs(z)-.5);
            double dy=Math.max(0,Math.abs(y+.5-1.62)-.5);
            if(dx*dx+dy*dy+dz*dz>reach*reach)continue;
            if(Nuker.inside(c,x,y,z,0,-1,d,y+.5,sample==0?0:1))
                cells.add(new Cell(x,y,z,Nuker.rank(c.sort,d,y)));
        }
        cells.sort(Comparator.comparingDouble(Cell::score));
        epoch=System.nanoTime();
        frozen=0;
    }

    int draw(SkillsScreen s,GuiGraphicsExtractor g,int y,MeteorOptions c,String id){
        int x=s.cx,w=s.cw,h=hidden?23:92;
        if(y+h+24<s.clipTop || y>s.clipBot)return y+h+24;
        if(hidden){
            s.ui.button(g,s.font(),id+"show","Show break preview",x,y,w,18,s.pmx,s.pmy,false,()->hidden=false);
        }else if(y+h>s.clipTop){
        var player=net.minecraft.client.Minecraft.getInstance().player;
        double reach=player==null?4.5:player.blockInteractionRange();
        int key=java.util.Objects.hash(sample,reach,c.mode,c.shape,c.range,c.sort,c.up,c.down,c.left,c.right,c.forward,c.back,c.listMode,c.ids,c.delay,c.limit,c.rotate,c.packets,c.lowLoad);
        var mine=com.ryclient.fish.config.ModConfig.get().mining;
        sample=(mine.instaBlocks!=null && !mine.instaBlocks.isEmpty()) || (mine.customBlocks!=null && mine.customBlocks.stream().anyMatch(b->b.toLowerCase(java.util.Locale.ROOT).contains("wheat")))?0:1;
        key=java.util.Objects.hash(key,sample);
        if(!ready || key!=signature){rebuild(c,reach);signature=key;ready=true;}
        long time=paused?frozen:System.nanoTime()-epoch;
        int batch=c.lowLoad || c.rotate || (!c.packets && sample!=0)?1:Math.clamp(c.limit,1,8);
        long step=200_000_000L*(1+Math.clamp(c.delay,c.lowLoad?1:0,20));
        int rounds=(cells.size()+batch-1)/batch;
        int turn=(int)((time/step)%(rounds+2));
        int first=Math.min(cells.size(),turn*batch);
        int color=0xff000000|Theme.hsv(c.hue,.65f,1f);
        GuiUtil.roundedRect(g,x,y,w,h-3,6,0xff121621);
        int unit=Math.clamp((w-138)/28,3,6);
        updateGrid(first,batch,color,unit);
        int size=unit*13;
        int gap=size+10;
        int tx=x+10+gap*2;
        for(int i=0;i<2;i++){
            int left=x+9+i*gap;
            g.text(s.font(),i==0?"Top":"Front",left,y+8,Ui.MUTED,false);
            if(texture!=null)g.blit(RenderPipelines.GUI_TEXTURED,GRID,left,y+23,(float)(i*size),0f,size,size,size*2,size,0xffffffff);
        }
        int room=x+w-tx-8;
        String[] lines={"Break preview",ORDER[Math.clamp(c.sort,0,3)]+"   "+first+" / "+cells.size(),
            cells.isEmpty()?"No sample targets":"White = you   /   Tint = next",
            "Your selected blocks   /   "+batch+" per batch"};
        for(int i=0;i<4;i++)g.text(s.font(),s.font().plainSubstrByWidth(lines[i],i==0?Math.max(1,room-38):room),tx,y+10+i*15,i==0?Ui.TEXT:Ui.MUTED,false);
        s.ui.button(g,s.font(),id+"hide","Hide",x+w-44,y+6,36,16,s.pmx,s.pmy,false,()->hidden=true);
        if(id.equals("MiningPage"))g.text(s.font(),s.font().plainSubstrByWidth(com.ryclient.mining.Miner.timing,room),tx,y+67,Ui.MUTED,false);
        }
        int width=(w-6)/3;
        for(int i=0;i<3;i++){
            int index=i;
            s.ui.button(g,s.font(),id+"tab"+i,TABS[i],x+i*(width+3),y+h,width,19,s.pmx,s.pmy,tab==i,()->{tab=index;s.openDrop=null;});
        }
        return y+h+24;
    }
}

