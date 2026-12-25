package dev.ipodmod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class IpodItemEntity extends ItemEntity {
   private static final float MAX_TILT = 40.0F;
   private static final float TILT_PER_SPEED = 160.0F;
   private float yaw = Float.NaN;
   private float tilt;
   private float tiltO;
   @Nullable
   private ItemEntity source;

   public IpodItemEntity(EntityType<? extends ItemEntity> type, Level level) {
      super(type, level);
   }

   void replacing(ItemEntity from) {
      this.source = from;
   }

   @Override
   public void m_8119_() {
      if (this.source != null) {
         this.takeOver(this.source);
         this.source = null;
      }

      super.m_8119_();
      if (this.m_9236_().f_46443_) {
         Vec3 v = this.m_20184_();
         if (Float.isNaN(this.yaw)) {
            double h = v.f_82479_ * v.f_82479_ + v.f_82481_ * v.f_82481_;
            this.yaw = h > 1.0E-4
               ? (float)Math.toDegrees(Math.atan2(-v.f_82479_, -v.f_82481_))
               : (float)(this.m_20148_().getLeastSignificantBits() & 65535L) * 360.0F / 65536.0F;
         }

         this.tiltO = this.tilt;
         float target = this.m_20096_() ? 0.0F : Mth.m_14036_((float)v.f_82480_ * 160.0F, -40.0F, 40.0F);
         this.tilt += (target - this.tilt) * 0.45F;
      }
   }

   private void takeOver(ItemEntity s) {
      CompoundTag t = s.m_20240_(new CompoundTag());
      this.lifespan = s.lifespan;
      if (t.m_128441_("PickupDelay")) {
         this.m_32010_(t.m_128448_("PickupDelay"));
      }

      if (t.m_128403_("Owner")) {
         this.m_266426_(t.m_128342_("Owner"));
      }

      if (t.m_128403_("Thrower")) {
         this.m_32052_(t.m_128342_("Thrower"));
      }

      if (s.m_32059_() >= s.lifespan - 1 && this.m_32059_() < s.m_32059_()) {
         this.m_32065_();
      }
   }

   @Override
   public ItemEntity m_32066_() {
      IpodItemEntity e = new IpodItemEntity(IpodMod.IPOD_ENTITY.get(), this.m_9236_());
      e.m_32045_(this.m_32055_().m_41777_());
      e.m_20359_(this);
      e.m_20256_(this.m_20184_());
      e.yaw = this.restYaw();
      e.tilt = this.tilt;
      e.tiltO = this.tiltO;
      return e;
   }

   @Override
   public AABB m_6921_() {
      return this.m_20191_().m_82377_(1.1, 0.25, 1.1);
   }

   public float restYaw() {
      return Float.isNaN(this.yaw) ? (float)(this.m_20148_().getLeastSignificantBits() & 65535L) * 360.0F / 65536.0F : this.yaw;
   }

   public float tilt(float partialTick) {
      return Mth.m_14179_(partialTick, this.tiltO, this.tilt);
   }
}
