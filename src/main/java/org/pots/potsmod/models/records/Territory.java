package org.pots.potsmod.models.records;

import net.minecraft.core.BlockPos;

public record Territory(String name, BlockPos minCorner, BlockPos maxCorner) {
   public Territory(String name, BlockPos minCorner, BlockPos maxCorner) {
      BlockPos lowerCorner = new BlockPos(
         Math.min(minCorner.getX(), maxCorner.getX()), Math.min(minCorner.getY(), maxCorner.getY()), Math.min(minCorner.getZ(), maxCorner.getZ())
      );
      BlockPos upperCorner = new BlockPos(
         Math.max(minCorner.getX(), maxCorner.getX()), Math.max(minCorner.getY(), maxCorner.getY()), Math.max(minCorner.getZ(), maxCorner.getZ())
      );
      this.name = name;
      this.minCorner = lowerCorner;
      this.maxCorner = upperCorner;
   }

   public boolean contains(BlockPos position) {
      BlockPos flattenedPosition = position.atY(this.minCorner.getY());
      return flattenedPosition.getX() >= this.minCorner.getX()
         && flattenedPosition.getX() <= this.maxCorner.getX()
         && flattenedPosition.getZ() >= this.minCorner.getZ()
         && flattenedPosition.getZ() <= this.maxCorner.getZ();
   }

   public int distanceSquaredTo(BlockPos position) {
      BlockPos center = this.center();
      return (int)center.distSqr(position.atY(center.getY()));
   }

   public BlockPos center() {
      return new BlockPos((this.minCorner.getX() + this.maxCorner.getX()) / 2, this.minCorner.getY(), (this.minCorner.getZ() + this.maxCorner.getZ()) / 2);
   }
}
