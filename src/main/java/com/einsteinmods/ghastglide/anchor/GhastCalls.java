package com.einsteinmods.ghastglide.anchor;

import com.einsteinmods.ghastglide.core.CallCruise;
import com.einsteinmods.ghastglide.core.CallProgress;
import com.einsteinmods.ghastglide.core.GlideSettings;
import com.einsteinmods.ghastglide.core.LeaveMode;
import com.einsteinmods.ghastglide.glide.ServerGlideSessions;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Calling the last-ridden ghast. The ghast is moved directly ({@link GhastMotion}) while vanilla AI
 * is held still by the anchor: vanilla {@code GhastMoveControl} only adds a small impulse every few
 * ticks and gives up on any target with blocks in the way, so it cannot reach ~6 blocks/s. A call
 * collides with blocks by default, whatever the caller's glide noclip setting: {@code Entity#move}
 * collides normally (for "Pass through blocks when called" see below). When a move is blocked
 * sideways the ghast climbs straight up until the way towards the target opens; when it is blocked
 * above or below (over a wall it just climbed, under a ceiling) it flies level until it can rise or
 * sink again. When it stops getting anywhere ({@link CallProgress}) it gives up and anchors where
 * it is, unless it already stopped near the caller ({@link #isNearEnough}: the spot beside them can
 * lie inside terrain, on a hillside), which counts as arrived. A ghast inside blocks or water when
 * called first gets out the way it does after a dismount ({@link DismountUnstuck}), then flies; a
 * call never stops that move (the timeout does not run during it, and a call that ends while it
 * waits leaves it pending).
 *
 * <p>In the open the ghast does not fly straight at the caller: it aims a little ahead of itself at
 * the height {@link CallCruise} gives, about 20 blocks over the ground, and glides down near the
 * end. One heightmap read per flight tick, and that ground also tells when to look out for liquids
 * ({@link #clearOfLiquid}). Under a roof, in caves or below the Nether's bedrock (the ghast is
 * below the heightmap) it keeps the straight line: rising would only press it against the ceiling,
 * away from doorways and tunnels at its own height.
 *
 * <p>With "Pass through blocks when called" in effect for the caller (server policy allowing
 * noclip; read once when the call starts) the ghast flies straight to the usual stop point through
 * blocks and water ({@link #isNoclipCall}: no cruise height, climbing nor giving up for lack of
 * progress). Within {@link CallCruise#LOOKAHEAD} of it, and again whenever the caller changes
 * block, it looks for a free spot near that point ({@link FreeSpots#nearStop}) and stops there.
 * With none (a narrow tunnel) it goes back to the last free spot it passed ({@link FreeTrail}),
 * faces the caller and ends as "cannot reach". Every end of such a call (also timeout, the caller
 * leaving) moves it out of any blocks it is left in, the way it does after a dismount ({@link
 * #end}). Boarding it mid-flight stays vanilla: a rider can board it inside blocks (accepted).
 *
 * <p>The ghast turns towards where it flies and only thrusts as much as it faces that way, speeds
 * up and brakes like default glide, and on arrival turns to face the caller before anchoring (a
 * caller whose leave mode is {@link LeaveMode#VANILLA} then gets it released to vanilla AI). A
 * ghast already near the caller when called does not move: it only turns to face them.
 *
 * <p>The caller hears the ghast's ambient sound and reads an action bar message when the call
 * starts, and another one when it arrives or gives up (only while still online and in the same
 * level: otherwise the call just ends). A caller too far to hear the ghast gets the same sound at
 * their own position ({@link #playForFarCaller}).
 */
public final class GhastCalls {
  public static final String OUT_OF_RANGE_MESSAGE = "message.ghastglide.ghast_out_of_range";
  public static final String STARTED_MESSAGE = "message.ghastglide.ghast_call_started";
  public static final String BUSY_MESSAGE = "message.ghastglide.ghast_busy";
  public static final String ARRIVED_MESSAGE = "message.ghastglide.ghast_arrived";
  public static final String CANNOT_REACH_MESSAGE = "message.ghastglide.ghast_cannot_reach";

  /** 30 seconds: enough for the default 100-block call with detours. */
  static final int MIN_CALL_TIMEOUT_TICKS = 600;

  /**
   * Timeout per block of call distance, the ratio of the minimum to the default distance: a longer
   * call gets proportionally longer before the ghast gives up and anchors where it is.
   */
  static final double CALL_TIMEOUT_TICKS_PER_BLOCK = 6.0;

  /**
   * Gap between the ghast's side and the caller (adult ghast centre ends 6 blocks away): close
   * enough to board in a few steps without the ghast feeling glued to the player.
   */
  static final double SIDE_CLEARANCE = 4.0;

  /** Yaw error under which the ghast snaps to the wanted yaw (arrival facing is then exact). */
  static final float YAW_SNAP_DEGREES = 2.0F;

  /**
   * Length of the virtual climb path: far enough that {@code ArrivalRamp} never brakes a climb (at
   * vertical top speed it brakes within ~1 block), since a climb ends when the way is clear.
   */
  static final Vec3 CLIMB_PATH = new Vec3(0.0, 16.0, 0.0);

  /**
   * Step added towards the target along a blocked axis while climbing or flying level: it only
   * tests whether the way has opened. Once it has, the same move already carries the ghast past the
   * edge (vanilla collision resolves the vertical step first, {@code Direction#axisStepOrder}).
   */
  static final double PROBE_STEP = 0.1;

  /**
   * Extra horizontal distance, beyond the stop distance, at which a ghast that stopped getting
   * anywhere still counts as arrived: two blocks, a few steps for the caller. Wider would accept
   * ghasts held back by an obstacle the caller has to walk around.
   */
  static final double NEAR_ENOUGH_MARGIN = 2.0;

  /**
   * Beyond this the ghast's own sound is too faint to count: an adult sounds at volume 4 ({@code
   * HappyGhast#getSoundVolume}), which the client fades linearly to nothing at 64 blocks, so this
   * is where it is at half volume. Closer callers hear the ghast and get nothing extra.
   */
  static final double FAR_CALLER_DISTANCE = 32.0;

  private static final float CALLER_SOUND_VOLUME = 1.0F;

  /**
   * How far ahead a move looks for liquids (a tick's flight is under half a block). Enough to level
   * out or rise before the box touches one.
   */
  static final double LIQUID_MARGIN = 1.5;

  /**
   * Over the heightmap, which counts liquids as ground, a ghast this high cannot reach one within
   * {@link #LIQUID_MARGIN}: the check is skipped, as it is for most of a flight.
   */
  static final double LIQUID_FREE_HEIGHT = 4.0;

  /**
   * Shortest wait between two searches for a stop spot while the ghast goes back for lack of one
   * and the caller keeps moving: one second. A search costs up to ~1 ms (open air all around a
   * closed bunker: every candidate free, none seeing the caller); a walking caller changes block
   * every 4-5 ticks.
   */
  static final int STOP_SPOT_RESEARCH_TICKS = 20;

  private static final double MIN_HORIZONTAL_LENGTH_SQUARED = 1.0E-4;

  private GhastCalls() {}

  /** The call key: ignored for players calling with a goat horn. */
  public static void onCallKey(Player player, ServerLevel level) {
    if (!callsWithHorn(player)) {
      requestCall(player, level);
    }
  }

  /** A goat horn played: calls only for players who chose that. */
  public static void onHornPlayed(Player player, ServerLevel level) {
    if (callsWithHorn(player)) {
      requestCall(player, level);
    }
  }

  /** Decided by the server: it holds every player's settings ({@code GlideSettingsPayload}). */
  private static boolean callsWithHorn(Player player) {
    GlideSettings settings = ServerGlideSessions.get(player);
    return settings != null && settings.callWithHorn();
  }

  /** Starts a call and tells the player when no ghast can come. */
  public static CallResult requestCall(Player player, ServerLevel level) {
    CallResult result = call(player, level);
    switch (result) {
      case OUT_OF_RANGE -> player.sendOverlayMessage(Component.translatable(OUT_OF_RANGE_MESSAGE));
      case BUSY -> player.sendOverlayMessage(Component.translatable(BUSY_MESSAGE));
      case STARTED -> {
        // Told by call(), which knows the ghast and its distance.
      }
    }
    return result;
  }

  /**
   * Starts a call when the last-ridden ghast is loaded and within the caller's effective call
   * distance ({@link ServerGlideSessions#callDistance}). {@code ServerLevel#getEntity(UUID)} only
   * finds loaded entities, so a ghast in unloaded chunks is out of range at any distance.
   *
   * <p>On start the ghast makes its ambient sound ({@code Mob#playAmbientSound}, heard by players
   * nearby, {@link #playForFarCaller} for the caller) and the caller is told how far it is; a ghast
   * already near says nothing until it has turned to face the caller ("arrived"). A ghast stuck in
   * blocks or water is marked to get unstuck first ({@link DismountUnstuck#markIfStuck}), so it
   * flies only once free; one flying through blocks does not wait, and is only "already near" when
   * its box is free.
   */
  public static CallResult call(Player player, ServerLevel level) {
    UUID ghastId = player.getAttached(GhastAttachments.LAST_RIDDEN_GHAST);
    double callDistance = ServerGlideSessions.callDistance(player);
    if (ghastId == null
        || !(level.getEntity(ghastId) instanceof HappyGhast ghast)
        || !ghast.isAlive()
        || ghast.distanceToSqr(player) > callDistance * callDistance) {
      return CallResult.OUT_OF_RANGE;
    }
    if (ghast.isVehicle() || ghast.isLeashed()) {
      return CallResult.BUSY;
    }
    LeaveMode leaveMode = GhastIdleDrift.leaveModeOf(player);
    GlideSettings settings = ServerGlideSessions.get(player);
    boolean throughBlocks = settings != null && settings.passThroughBlocksWhenCalled();
    GhastAnchors.anchor(ghast, leaveMode);
    if (!throughBlocks) {
      DismountUnstuck.markIfStuck(ghast);
    }
    boolean alreadyNear =
        !DismountUnstuck.isActive(ghast)
            && isAlreadyNear(ghast, player)
            && (!throughBlocks || FreeSpots.isFree(ghast, ghast.getBoundingBox()));
    GhastCall call =
        GhastCall.started(
            player,
            leaveMode,
            alreadyNear,
            callTimeoutTicks(callDistance),
            ghast.getY(),
            CallCruise.startHeight(groundY(ghast), ghast.getY(), highestY(ghast)),
            throughBlocks);
    FreeTrail trail = call.trail();
    if (trail != null) {
      // The start counts as passed: a ghast flush against a wall never passes another free spot.
      trail.update(ghast);
    }
    ghast.setAttached(GhastAttachments.CALL, call);
    ghast.playAmbientSound();
    playForFarCaller(player, ghast);
    if (!alreadyNear) {
      player.sendOverlayMessage(
          Component.translatable(STARTED_MESSAGE, Math.round(ghast.distanceTo(player))));
    }
    return CallResult.STARTED;
  }

  /**
   * The ghast's ambient sound at a far caller's position, for them alone: {@code Level#playSound}
   * would reach every player around them, and {@code ServerPlayer} has no method for this, so the
   * packet is sent directly (as {@code ServerLevel#playSeededSound} builds it). One packet per
   * call.
   */
  private static void playForFarCaller(Player player, HappyGhast ghast) {
    if (player instanceof ServerPlayer serverPlayer
        && ghast.distanceToSqr(player) > FAR_CALLER_DISTANCE * FAR_CALLER_DISTANCE) {
      serverPlayer.connection.send(
          new ClientboundSoundPacket(
              BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.HAPPY_GHAST_AMBIENT),
              ghast.getSoundSource(),
              player.getX(),
              player.getY(),
              player.getZ(),
              CALLER_SOUND_VOLUME,
              ghast.getVoicePitch(),
              ghast.getRandom().nextLong()));
    }
  }

  /** True while {@code ghast} flies a call through blocks (noclip collision, server only). */
  public static boolean isNoclipCall(HappyGhast ghast) {
    GhastCall call = ghast.getAttached(GhastAttachments.CALL);
    return call != null && call.passesThroughBlocks();
  }

  /**
   * Ticks a call within {@code callDistance} blocks may last before the ghast gives up, not
   * counting the ticks it spends moving out of blocks or water ({@link DismountUnstuck} has its own
   * timeout).
   */
  static int callTimeoutTicks(double callDistance) {
    return Math.max(
        MIN_CALL_TIMEOUT_TICKS, (int) Math.ceil(callDistance * CALL_TIMEOUT_TICKS_PER_BLOCK));
  }

  /** One flight step of an ongoing call; the anchor keeps vanilla AI still meanwhile. */
  static void tick(HappyGhast ghast) {
    GhastCall call = ghast.getAttached(GhastAttachments.CALL);
    if (call == null) {
      return;
    }
    Player caller = call.caller();
    if (!caller.isAlive() || caller.isRemoved() || caller.level() != ghast.level()) {
      end(ghast, call);
      return;
    }
    if (DismountUnstuck.isMoving(ghast)) {
      // DismountUnstuck ticks right after this; the timeout waits until it is out of blocks.
      return;
    }
    if (call.remainingTicks() <= 0) {
      giveUp(ghast, call);
      return;
    }
    if (DismountUnstuck.isActive(ghast)) {
      // Waiting for a player to step off its head before moving out of blocks.
      ghast.setAttached(GhastAttachments.CALL, call.waited());
      return;
    }
    if (call.passesThroughBlocks()) {
      flyThroughBlocks(ghast, call);
      return;
    }
    Vec3 offset =
        call.alreadyNear() ? Vec3.ZERO : targetBeside(ghast, caller).subtract(ghast.position());
    double distance = offset.length();
    if (distance <= GhastMotion.ARRIVAL_TOLERANCE) {
      float callerYaw =
          GhastMotion.yawOf(caller.getX() - ghast.getX(), caller.getZ() - ghast.getZ());
      if (GhastMotion.turnToward(ghast, callerYaw, YAW_SNAP_DEGREES) == 0.0F) {
        GhastAnchors.anchor(ghast, call.leaveMode());
        caller.sendOverlayMessage(Component.translatable(ARRIVED_MESSAGE));
      } else {
        ghast.setAttached(GhastAttachments.CALL, call.waited());
      }
      return;
    }
    // Progress of the previous move, measured from where it left the ghast.
    boolean closer = CallProgress.isCloser(distance, call.closestDistance());
    boolean higher = CallProgress.isHigher(ghast.getY(), call.peakHeight());
    int stalledTicks = CallProgress.stalledTicks(closer || higher, call.stalledTicks());
    if (CallProgress.hasStalled(stalledTicks)) {
      if (isNearEnough(ghast, caller)) {
        // Stopped beside the caller (target inside terrain): turn to face them, then arrive.
        ghast.setAttached(GhastAttachments.CALL, call.stoppedNear());
      } else {
        giveUp(ghast, call);
      }
      return;
    }
    // A new height restarts the distance record: climbing first moves away from the target.
    double closestDistance = closer || higher ? distance : call.closestDistance();
    double peakHeight = higher ? ghast.getY() : call.peakHeight();
    double groundY = groundY(ghast);
    double cruiseY = CallCruise.nextHeight(call.cruiseY(), groundY, highestY(ghast));
    Vec3 aim = clearOfLiquid(ghast, cruiseAim(ghast, offset, groundY, cruiseY), groundY);
    double speed;
    if (call.blockedSideways()) {
      speed = climb(ghast, aim, call.speed());
    } else if (call.blockedVertically()) {
      speed = flyLevel(ghast, aim, call.speed());
    } else {
      speed = fly(ghast, aim, call.speed());
    }
    // Read right after the move (vanilla only updates verticalCollision on vertical moves).
    boolean blockedSideways = ghast.horizontalCollision;
    boolean blockedVertically = aim.y != 0.0 && ghast.verticalCollision;
    ghast.setAttached(
        GhastAttachments.CALL,
        call.advanced(
            speed,
            blockedSideways,
            blockedVertically,
            closestDistance,
            peakHeight,
            stalledTicks,
            cruiseY));
  }

  /**
   * One flight step through blocks: straight at the usual stop point ({@link #targetBeside}) and,
   * near it, at the stop spot chosen there ({@link #withStopSpot}); on arrival it turns to face the
   * caller and ends ("arrived" at a free spot near them, else "cannot reach"). Cost per tick
   * without a search: one stop point, one noclip move and one block comparison ({@link
   * FreeTrail#update}; a box check when the ghast enters a new block).
   */
  private static void flyThroughBlocks(HappyGhast ghast, GhastCall call) {
    Player caller = call.caller();
    GhastCall current = call;
    Vec3 offset;
    if (call.alreadyNear()) {
      offset = Vec3.ZERO;
    } else {
      Vec3 beside = targetBeside(ghast, caller);
      current = withStopSpot(ghast, call, beside);
      Vec3 spot = current.stopSpot();
      offset = (spot == null ? beside : spot).subtract(ghast.position());
    }
    if (offset.length() > GhastMotion.ARRIVAL_TOLERANCE) {
      double speed = fly(ghast, offset, current.speed());
      FreeTrail trail = current.trail();
      if (trail != null) {
        trail.update(ghast);
      }
      ghast.setAttached(GhastAttachments.CALL, current.flownThroughBlocks(speed));
      return;
    }
    float callerYaw = GhastMotion.yawOf(caller.getX() - ghast.getX(), caller.getZ() - ghast.getZ());
    if (GhastMotion.turnToward(ghast, callerYaw, YAW_SNAP_DEGREES) != 0.0F) {
      ghast.setAttached(GhastAttachments.CALL, current.waited());
      return;
    }
    end(ghast, current);
    boolean arrived = current.alreadyNear() || current.stopSpotFree();
    caller.sendOverlayMessage(
        Component.translatable(arrived ? ARRIVED_MESSAGE : CANNOT_REACH_MESSAGE));
  }

  /**
   * {@code call} with the stop spot to fly to, null while it is still far from the stop point
   * {@code beside}. Kept while the caller stays in the same block; otherwise searched again ({@link
   * FreeSpots#nearStop}) when within {@link CallCruise#LOOKAHEAD} of {@code beside}, or when it is
   * going back for lack of a free spot (it may be far by then; at most once per {@link
   * #STOP_SPOT_RESEARCH_TICKS}, since the caller may keep walking far from it). With no free spot
   * near the caller it is the last free spot passed ({@link FreeTrail}), or {@code beside} itself
   * when there is none ({@link #end} then gets the ghast out of blocks).
   */
  private static GhastCall withStopSpot(HappyGhast ghast, GhastCall call, Vec3 beside) {
    Player caller = call.caller();
    long callerBlock = caller.blockPosition().asLong();
    Vec3 known = call.stopSpot();
    if (known != null && call.stopSpotCallerBlock() == callerBlock) {
      return call;
    }
    boolean goingBack = known != null && !call.stopSpotFree();
    if (goingBack && call.stopSpotSearchedAt() - call.remainingTicks() < STOP_SPOT_RESEARCH_TICKS) {
      return call;
    }
    if (!goingBack
        && ghast.position().distanceToSqr(beside) > CallCruise.LOOKAHEAD * CallCruise.LOOKAHEAD) {
      return known == null ? call : call.withStopSpot(null, false, callerBlock);
    }
    Vec3 spot = FreeSpots.nearStop(ghast, beside, caller);
    if (spot != null) {
      return call.withStopSpot(spot, true, callerBlock);
    }
    FreeTrail trail = call.trail();
    Vec3 back = trail != null && trail.isRecorded() ? trail.position() : beside;
    return call.withStopSpot(back, false, callerBlock);
  }

  /** First free height above the ground under the ghast: liquids count, leaves do not. */
  private static int groundY(HappyGhast ghast) {
    return ghast
        .level()
        .getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ghast.getBlockX(), ghast.getBlockZ());
  }

  /** Highest feet height at which the ghast fits below the top of the world. */
  private static double highestY(HappyGhast ghast) {
    return ghast.level().getMaxY() + 1.0 - ghast.getBbHeight();
  }

  /**
   * Where to fly this tick, relative to the ghast: {@link CallCruise#LOOKAHEAD} blocks along the
   * way to the {@code offset} target at the cruise profile's height, or the target itself when
   * closer than that (the last stretch lands on it exactly) or below the heightmap (under a roof).
   */
  private static Vec3 cruiseAim(HappyGhast ghast, Vec3 offset, double groundY, double cruiseY) {
    double horizontal = offset.horizontalDistance();
    if (horizontal <= CallCruise.LOOKAHEAD || ghast.getY() < groundY) {
      return offset;
    }
    double scale = CallCruise.LOOKAHEAD / horizontal;
    double aimY = CallCruise.aimHeight(cruiseY, ghast.getY() + offset.y, horizontal);
    return new Vec3(offset.x * scale, aimY - ghast.getY(), offset.z * scale);
  }

  /**
   * Keeps a call out of liquids (as {@link DismountUnstuck} keeps ghasts out of them): an {@code
   * aim} that would take the box into one flies level instead, or straight up when level does too
   * (a waterfall). A target in the water leaves the ghast hovering over it, which counts as
   * arriving ({@link #isNearEnough}). Costs one box scan, only when flying low.
   */
  private static Vec3 clearOfLiquid(HappyGhast ghast, Vec3 aim, double groundY) {
    if (ghast.getY() - groundY > LIQUID_FREE_HEIGHT || !entersLiquid(ghast, aim)) {
      return aim;
    }
    Vec3 level = new Vec3(aim.x, 0.0, aim.z);
    return aim.y < 0.0 && !entersLiquid(ghast, level)
        ? level
        : new Vec3(0.0, CallCruise.LOOKAHEAD, 0.0);
  }

  private static boolean entersLiquid(HappyGhast ghast, Vec3 direction) {
    Level level = ghast.level();
    AABB box = ghast.getBoundingBox();
    return level.containsAnyLiquid(box.expandTowards(direction.normalize().scale(LIQUID_MARGIN)));
  }

  /**
   * Ends the call ({@link #end}) and tells the caller: "arrived" when the ghast is already near
   * enough (timed out while turning to face them, or stopped beside them), else "cannot reach".
   */
  private static void giveUp(HappyGhast ghast, GhastCall call) {
    Player caller = call.caller();
    end(ghast, call);
    boolean arrived =
        !DismountUnstuck.isActive(ghast)
            && (call.passesThroughBlocks()
                ? isAtFreeStopSpot(ghast, call)
                : isNearEnough(ghast, caller));
    caller.sendOverlayMessage(
        Component.translatable(arrived ? ARRIVED_MESSAGE : CANNOT_REACH_MESSAGE));
  }

  /**
   * Anchors where the ghast is: outside blocks, since a colliding call never flies through any and
   * a call through blocks first marks the ghast to get out of them ({@link
   * DismountUnstuck#markIfStuck}; a free box is left alone). A ghast still waiting to get out of
   * blocks or water only drops the call: it was anchored with the call's leave mode when the call
   * started, and {@link DismountUnstuck} still moves it out once free of players.
   */
  private static void end(HappyGhast ghast, GhastCall call) {
    if (call.passesThroughBlocks()) {
      DismountUnstuck.markIfStuck(ghast);
    }
    if (DismountUnstuck.isActive(ghast)) {
      ghast.removeAttached(GhastAttachments.CALL);
    } else {
      GhastAnchors.anchor(ghast, call.leaveMode());
    }
  }

  /**
   * A call through blocks has arrived only at the free spot it chose near the caller (up to ~5.8
   * blocks from the usual stop point, so {@link #isNearEnough} does not fit), or when it was
   * already near.
   */
  private static boolean isAtFreeStopSpot(HappyGhast ghast, GhastCall call) {
    Vec3 spot = call.stopSpot();
    return call.alreadyNear()
        || (call.stopSpotFree()
            && spot != null
            && spot.distanceTo(ghast.position()) <= GhastMotion.ARRIVAL_TOLERANCE);
  }

  /**
   * A ghast that stopped getting anywhere but is as good as beside the caller: within {@link
   * #NEAR_ENOUGH_MARGIN} of the stop distance horizontally, feet heights at most one ghast height
   * apart (as {@link #isAlreadyNear}) and nothing solid between them (vanilla {@code
   * LivingEntity#hasLineOfSight}, eye to eye through collision shapes). The line of sight is what
   * keeps a ghast stuck behind a wall, or above the roof the caller stands under, from counting as
   * arrived at the same distance. Runs once per call, when it gives up.
   */
  private static boolean isNearEnough(HappyGhast ghast, Player caller) {
    double reach = stopDistance(ghast) + NEAR_ENOUGH_MARGIN;
    double deltaX = ghast.getX() - caller.getX();
    double deltaZ = ghast.getZ() - caller.getZ();
    return deltaX * deltaX + deltaZ * deltaZ <= reach * reach
        && Math.abs(ghast.getY() - caller.getY()) <= ghast.getBbHeight()
        && ghast.hasLineOfSight(caller);
  }

  /** Straight towards the target, thrusting as much as the ghast faces it; returns the speed. */
  private static double fly(HappyGhast ghast, Vec3 offset, double speed) {
    return GhastMotion.moveToward(
        ghast, offset, speed, faceAndThrust(ghast, offset), GhastMotion.HORIZONTAL_TOP_SPEED);
  }

  /**
   * Straight up at vertical top speed, probing towards the target sideways ({@link #PROBE_STEP}),
   * while turning to face it; returns the climb speed.
   */
  private static double climb(HappyGhast ghast, Vec3 offset, double speed) {
    faceAndThrust(ghast, offset);
    double horizontal = offset.horizontalDistance();
    double probeScale = horizontal > 0.0 ? PROBE_STEP / horizontal : 0.0;
    Vec3 probe = new Vec3(offset.x * probeScale, 0.0, offset.z * probeScale);
    return GhastMotion.moveProbing(
        ghast, CLIMB_PATH, speed, GhastMotion.FULL_THRUST, GhastMotion.VERTICAL_TOP_SPEED, probe);
  }

  /**
   * Level towards the point above or below the target, probing towards it vertically ({@link
   * #PROBE_STEP}); returns the horizontal speed.
   */
  private static double flyLevel(HappyGhast ghast, Vec3 offset, double speed) {
    double thrust = faceAndThrust(ghast, offset);
    Vec3 path = new Vec3(offset.x, 0.0, offset.z);
    Vec3 probe = new Vec3(0.0, Math.copySign(PROBE_STEP, offset.y), 0.0);
    return GhastMotion.moveProbing(
        ghast, path, speed, thrust, GhastMotion.HORIZONTAL_TOP_SPEED, probe);
  }

  /**
   * Turns towards the target's horizontal direction and returns how much of a full thrust that
   * facing allows (none while facing more than 90 degrees away); full thrust straight up or down.
   */
  private static double faceAndThrust(HappyGhast ghast, Vec3 offset) {
    if (offset.horizontalDistanceSqr() < MIN_HORIZONTAL_LENGTH_SQUARED) {
      return GhastMotion.FULL_THRUST;
    }
    float yawError =
        GhastMotion.turnToward(ghast, GhastMotion.yawOf(offset.x, offset.z), YAW_SNAP_DEGREES);
    return Math.max(0.0, Math.cos(Math.toRadians(yawError)));
  }

  /** Beside the caller at their feet height, on the side the ghast comes from. */
  private static Vec3 targetBeside(HappyGhast ghast, Player caller) {
    Vec3 horizontal = new Vec3(ghast.getX() - caller.getX(), 0.0, ghast.getZ() - caller.getZ());
    if (horizontal.lengthSqr() < MIN_HORIZONTAL_LENGTH_SQUARED) {
      horizontal = Vec3.directionFromRotation(0.0F, caller.getYRot());
    }
    return caller.position().add(horizontal.normalize().scale(stopDistance(ghast)));
  }

  /**
   * Within the stop distance horizontally and vertically overlapping the caller's feet (feet
   * heights at most one ghast height apart): flying would only move the ghast away or onto them.
   */
  private static boolean isAlreadyNear(HappyGhast ghast, Player caller) {
    double stopDistance = stopDistance(ghast);
    double deltaX = ghast.getX() - caller.getX();
    double deltaZ = ghast.getZ() - caller.getZ();
    return deltaX * deltaX + deltaZ * deltaZ <= stopDistance * stopDistance
        && Math.abs(ghast.getY() - caller.getY()) <= ghast.getBbHeight();
  }

  /** Horizontal distance from the caller to the ghast's centre where a call stops. */
  private static double stopDistance(HappyGhast ghast) {
    return ghast.getBbWidth() / 2.0 + SIDE_CLEARANCE;
  }
}
