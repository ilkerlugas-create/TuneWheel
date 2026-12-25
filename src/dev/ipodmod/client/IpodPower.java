package dev.ipodmod.client;

import java.util.Map;
import java.util.UUID;

final class IpodPower {
   static final long OFF_FADE = 300000000L;
   static final long ON_FADE = 200000000L;
   private static final Map<UUID, IpodPower.State> STATES = Ipods.map();

   private IpodPower() {
   }

   private static IpodPower.State st() {
      return Ipods.of(STATES, IpodPower.State::new);
   }

   static void forgetAll() {
      STATES.clear();
   }

   static boolean isOn() {
      return st().on;
   }

   static void turnOff() {
      IpodPower.State s = st();
      if (s.on) {
         s.from = dark();
         s.on = false;
         s.changedAt = System.nanoTime();
      }
   }

   static void wake() {
      IpodPower.State s = st();
      if (!s.on) {
         s.from = dark();
         s.on = true;
         s.changedAt = System.nanoTime();
      }
   }

   static void resumeOnWake(boolean resume) {
      st().resume = resume;
   }

   static boolean takeResume() {
      IpodPower.State s = st();
      boolean r = s.resume;
      s.resume = false;
      return r;
   }

   static float dark() {
      IpodPower.State s = st();
      if (s.changedAt == 0L) {
         return s.on ? 0.0F : 1.0F;
      } else {
         return s.on
            ? s.from * (1.0F - Motion.decelerate(Motion.progress(s.changedAt, 200000000L)))
            : s.from + (1.0F - s.from) * Motion.decelerate(Motion.progress(s.changedAt, 300000000L));
      }
   }

   private static final class State {
      boolean on = true;
      long changedAt;
      float from;
      boolean resume;
   }
}
