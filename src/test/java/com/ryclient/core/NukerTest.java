package com.ryclient.core;
import com.ryclient.fish.config.ModConfigSections.MeteorOptions;
public class NukerTest {
 public static void main(String[] args){
  var c=new MeteorOptions();
  assert Nuker.inside(c,0,0,0,0,1,16,0,1);
  assert !Nuker.inside(c,0,0,0,0,1,16.01,0,1);
  assert !Nuker.inside(c,0,-1,0,0,1,1,-.5f,1);
  c.mode=2;
  assert !Nuker.inside(c,0,0,0,0,1,1,0,1);
  assert Nuker.inside(c,0,0,0,0,1,1,0,0);
  c.mode=0;c.shape=1;
  assert Nuker.inside(c,3,-3,3,0,1,27,-3,1);
  assert !Nuker.inside(c,4,0,0,0,1,16,0,1);
  c.shape=2;c.right=3;c.left=1;
  for(int[] f:new int[][]{{0,1},{0,-1},{1,0},{-1,0}}){
   assert Nuker.inside(c,-3*f[1],0,3*f[0],f[0],f[1],9,0,1);
   assert !Nuker.inside(c,3*f[1],0,-3*f[0],f[0],f[1],9,0,1);
  }
  assert !Nuker.inside(c,0,0,0,0,1,0,0,-1);
  assert Nuker.rank(1,1,5)<Nuker.rank(1,4,5);
  assert Nuker.rank(2,1,5)>Nuker.rank(2,4,5);
  assert Nuker.rank(3,30,6)<Nuker.rank(3,1,5);
  c.ids="wheat, Stone mod:ore";
  c.listMode=1;
  assert Nuker.permitted(c,"minecraft:wheat");
  assert Nuker.permitted(c,"minecraft:stone");
  assert Nuker.permitted(c,"mod:ore");
  assert !Nuker.permitted(c,"minecraft:coal");
  c.ids="";
  assert !Nuker.permitted(c,"minecraft:wheat");
  c.listMode=2;c.ids="wheat";
  assert !Nuker.permitted(c,"minecraft:wheat");
  assert Nuker.permitted(c,"minecraft:stone");
  System.out.println("Target and filter tests passed");
 }
}
