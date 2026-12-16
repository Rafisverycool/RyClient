package com.ryclient.mining;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.*;
public class Check {
 public static void main(String[] args) {
  var start=new BlockPos(0,65,0);
  var edge=start.east(12);
  var other=start.west(3);
  var feet=Vec3.atBottomCenterOf(start).add(0,-.0625,0);
  var east=new Vec3(1,0,0);
  var soil=new HashSet<BlockPos>();
  for(int i=0;i<=12;i++)soil.add(start.east(i));
  soil.add(other);soil.add(start.north(7));
  var field=WheatWalk.connected(start,soil::contains);
  assert field.size()==13 && !field.contains(other);
  var ripe=new HashSet<>(List.of(edge,other,start.north(7)));
  var w=new WheatWalk();
  assert w.plan(feet,east,8,0,false,soil::contains,ripe::contains).equals(edge);
  ripe.remove(edge);
  assert w.plan(feet,east,8,1,false,soil::contains,ripe::contains)==null;
  ripe.add(edge);
  assert w.plan(feet,east,8,5,false,soil::contains,ripe::contains).equals(edge);
  ripe.remove(edge);
  assert w.plan(feet,east,8,6,true,soil::contains,ripe::contains)==null;
  assert w.plan(feet,east,8,10,false,soil::contains,ripe::contains)==null;
  assert w.plan(feet,east,8,14,false,soil::contains,ripe::contains).equals(other);
  System.out.println("Far edge, delayed crop update, busy guard and nearest plot passed");
  w=new WheatWalk();
  ripe.clear();ripe.add(start.east(7));ripe.add(start.east(8));
  assert w.plan(feet,east,16,0,true,soil::contains,ripe::contains).equals(start.east(7));
  ripe.remove(start.east(7));ripe.add(start.east(1));
  assert w.plan(feet,east,16,1,false,soil::contains,ripe::contains).equals(start.east(7));
  for(int i=0;i<29;i++)assert !w.stalled(feet);
  assert w.stalled(feet);
  w.reroute(feet,32);
  assert !w.stalled(feet);
  w.reroute(feet,64);
  assert w.plan(feet,east,16,65,false,soil::contains,ripe::contains).equals(start.east(1));
  System.out.println("Stable patch, blocked route, retry and alternate target passed");
  w=new WheatWalk();ripe.clear();
  for(int t=0;t<80;t++)assert w.plan(feet,east,8,t,false,soil::contains,ripe::contains)==null;
  ripe.add(start.east(2));
  assert w.plan(feet,east,8,120,false,soil::contains,ripe::contains).equals(start.east(2));
  System.out.println("Idle and regrowth passed");
  soil.clear();ripe.clear();
  for(int x=0;x<30;x++)for(int z=0;z<10;z++)if(x<14 || x>=18)soil.add(start.offset(x,0,z));
  ripe.addAll(soil);
  var sim=new WheatWalk();
  Vec3 loc=feet, heading=east;
  int turns=0, blocked=0, entered=-1;
  for(int t=0;t<1500&&!ripe.isEmpty();t++){
    final Vec3 at=loc;
    BlockPos harvested=WheatWalk.nearest(ripe,at,4,pp->true);
    if(harvested!=null)ripe.remove(harvested);
    BlockPos g=sim.plan(at,heading,32,t,harvested!=null,soil::contains,ripe::contains);
    if(g==null)continue;
    if(g.getX()>=18){
     assert ripe.stream().noneMatch(pp->pp.getX()<14) : "left plot early";
     if(entered<0)entered=t;
    }
    if(sim.stalled(at)){sim.reroute(at,t);blocked++;continue;}
    if(t<32)continue;
    Vec3 delta=Vec3.atBottomCenterOf(g).subtract(at);
    if(delta.length()<1.1){if(harvested==null)sim.reroute(at,t);continue;}
    if(heading.dot(delta.normalize())<0)turns++;
    heading=delta.normalize();
    loc=at.add(heading.scale(.17));
  }
  assert entered>0 && blocked>0 && ripe.isEmpty() : "unharvested "+ripe.size();
  System.out.println("260 crops, 2 plots, entered second at tick "+entered+", recoveries "+blocked+", >90 degree turns "+turns);
 }
}
