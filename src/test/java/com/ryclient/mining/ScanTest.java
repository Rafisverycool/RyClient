package com.ryclient.mining;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
public class ScanTest {
 public static void main(String[] args) {
  var scan=new Miner.TravelScan();
  for(int r:new int[]{0,1,8,24,48}){
   var seen=new HashSet<BlockPos>();
   BlockPos p;
   while((p=scan.next(BlockPos.ZERO,r))!=null){
    assert seen.add(p.immutable());
    assert Math.abs(p.getY())<=12;
    assert p.getX()*p.getX()+p.getZ()*p.getZ()<=r*r;
   }
   int count=0;
   for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(x*x+z*z<=r*r)count+=25;
   assert seen.size()==count;
   System.out.println(r+" blocks: "+count+" unique positions");
   scan.reset();
  }
 }
}
