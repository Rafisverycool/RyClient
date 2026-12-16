package com.ryclient.core;
import net.minecraft.core.BlockPos;
import java.util.*;
public class BatchTest {
    record Hit(BlockPos p,double score){}
    public static void main(String[] args) {
        Random random=new Random(31);
        var b=new Nuker.Batch();
        int runs=0;
        var pos=new BlockPos.MutableBlockPos();
        for(int limit=1;limit<=8;limit++)for(int sort=0;sort<=3;sort++)for(int n:new int[]{0,1,6,16,128,729,3375}){
            b.size=0;
            List<Hit> all=new ArrayList<>();
            for(int i=0;i<n;i++){
                pos.set(i,random.nextInt(13)-6,0);
                double score=Nuker.rank(sort,random.nextInt(100),pos.getY());
                b.offer(pos,score,limit);
                all.add(new Hit(pos.immutable(),score));
            }
            all.sort(Comparator.comparingDouble(Hit::score));
            assert b.size==Math.min(limit,n);
            for(int i=0;i<b.size;i++)assert all.get(i).p.equals(b.positions[i]);
            runs++;
        }
        System.out.println("Stable order comparisons passed: "+runs);
    }
}
