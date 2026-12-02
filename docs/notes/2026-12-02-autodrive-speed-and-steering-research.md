# AutoDrive speed and steering: how AD drives a course, and what the editor should do

Date: 2026-12-02. Status: research note (read-only investigation, no code changed).

Question: in FS25 with AutoDrive 3.0.1.4, vehicles do not follow traces drawn by the editor
(curves from `AdaptiveSpacing` with "Target speed" 50 km/h, and reverse-parking manoeuvres from
`ReverseParkingPlanner`). They cut inside curves and manoeuvres fail. Why, can we simulate it
outside the game, and what should the editor change?

## Sources and how to read the citations

- **AD** = installed mod `~/FS25/mods/FS25_AutoDrive.zip`, `modDesc.xml` version 3.0.1.4, extracted
  to a scratch directory and read there (nothing copied into any repo). `scripts/Modules/DrivePathModule.lua`
  is byte-identical to upstream `Stephan-S/FS25_AutoDrive` HEAD (commit 8fc6741, `diff` empty).
  AD is MIT-licensed, but per project policy we re-implement behaviour from this note, we do not copy code.
- **Base** = FS25 base-game Lua from the mirror `MyGameSteamOfficial/fs25-lua-api` (commit 9478ee9,
  2025-02-26). The `Dukefarming/FS25-lua-scripting` repo named in our project docs does **not**
  contain `vehicles/` (no AIVehicleUtil, Wheels, Drivable), so it could not be used. Caveat: the
  mirror predates game patch 1.16; the functions below may have changed since (unverified).
- **Issues** = AD GitHub issues #121, #168, #253, #486, read via the GitHub API.
- **[model]** marks a claim from reasoning or general knowledge, not from a file I read.
- **[sim]** marks a number from a throw-away kinematic simulation I wrote for this note
  (scratchpad, Python, flat ground, not calibrated against the game).

Line numbers: `DPM` = `scripts/Modules/DrivePathModule.lua`, `SDM` = `scripts/Modules/SpecialDrivingModule.lua`,
`ADU` = `scripts/Utils/AutoDriveUtilFuncs.lua`, `UF` = `scripts/Utils/UtilFuncs.lua`.

---

## 1. How AutoDrive drives forwards (Lua, fully reproducible)

### 1.1 The loop

`ADDrivePathModule:followWaypoints(dt)` runs every frame (DPM 276-393). Per frame it:

1. resets `self.acceleration = 1` and `self.speedLimit = stateModule:getSpeedLimit()` (the road
   speed set in the AD HUD) **unconditionally** (DPM 283, 286);
2. on one frame out of four only (`(g_updateLoopIndex + vehicle.id) % PERF_FRAMES_HIGH == 0`,
   DPM 287; `AutoDrive.PERF_FRAMES_HIGH = 4`, `AutoDrive.lua` 71) it lowers `speedLimit` by the
   field limit, the corner rule, the near-target rule, the steering-angle rule and the trigger rule
   (DPM 288-336);
3. computes the target point (DPM 348) and the direction to it from the AI steering node (DPM 349-352);
4. brakes actively when the speed exceeds `speedLimit` by more than 6 km/h (`MAX_SPEED_DEVIATION = 6`,
   DPM 5), with `acceleration = -min(0.6, speedDiff * 0.05)` and a hysteresis released at 0.25 km/h
   (DPM 362-371);
5. calls `AutoDrive.driveInDirection(vehicle, dt, maxAngle, acceleration, 0.8, maxAngle, true, true, lx, lz, speedLimit, 1)`
   (DPM 385), a thin wrapper over the base game's `AIVehicleUtil.driveInDirection` (UF 1310-1322).

**Finding A (code reading, effect in game not yet measured).** Because step 1 resets the limit
every frame and step 2 lowers it only every fourth frame, the corner limit reaches the motor on
25 % of frames. On the other 75 % the base game receives the full road limit:
`motor:setSpeedLimit(maxSpeed)` (Base `AIVehicleUtil.lua` 183) has no smoothing
(Base `VehicleMotor.lua` 2450-2452), and the base over-speed brake resets its ramp timer to 0 as
soon as the speed is under the limit (Base `WheelsUtil.lua` 415-428, `overSpeedTimer = 0` at 427).
AD's own brake also sees `speedDiff < 0` on those frames, so the hysteresis drops (DPM 364-366).
Expected effect [model]: braking into a corner is weak and intermittent, the accelerator is
re-applied three frames out of four, and a fast vehicle arrives at the curve well above the
"allowed" speed. This matches Géraud's pickup observation, but it must be confirmed with the
recorder (section 4) before being reported upstream.

### 1.2 The corner speed rule

- `getMaxSpeedForAngle(angle)` (DPM 583-598): under 5° no limit; from 5° to 50°
  `12 + 48 * (1 - clamp(angle - 5, 0, 25) / 25)` km/h, so 60 km/h at 5°, linear down to 12 km/h at
  30°, flat 12 km/h from 30° to 50°; 3 km/h at 50° and more. The result is multiplied by the
  **Corner speed** setting, 50 % to 200 %, default 100 %, **per vehicle** (`Settings.lua` 896-906,
  `isVehicleSpecific = true`).
- The angle is **the turn at one node between its two links**, in X/Z only
  (`AutoDrive.angleBetween`, `atan2` on x and z, UF 310-316), taken at
  `wp[cur+k-1]` between `wp[cur+k-2]→wp[cur+k-1]` and `wp[cur+k-1]→wp[cur+k]` (DPM 482-491).
- AD takes the **maximum** of these per-node angles, never a sum, over the nodes ahead
  (DPM 497-504; `self.turnAngle` sums them but is used only for the blinkers, DPM 497, 776-787).
- The window is the smaller of two limits (DPM 463-514):
  - **at most 20 nodes** ahead (`MAXLOOKAHEADPOINTS = 20`, DPM 4, loop DPM 481);
  - nodes whose straight-line distance from the current waypoint is at most
    `distanceToLookAhead - distance(vehicle, current waypoint)` (DPM 476, 501), where
    `distanceToLookAhead = min(20 * massFactor * speedFactor, 150)` m,
    `massFactor = clamp((totalMass + 20) / 30, 1, 3)`, `speedFactor = clamp((km/h + 10) / 20, 0.25, 4)`,
    and at low speed `massFactor = min(speedFactor, massFactor)` (DPM 453-461). Mass is
    `getTotalMass(false)`, in tonnes [model].
- AD has **no per-node speed**. Maintainers refused it explicitly (issue #121: "Such a feature will
  not come"), and they advise the opposite of what our AdaptiveSpacing does: "more waypoints =
  smaller angles = higher speed; less waypoints = greater angles = lower speed" (issue #253).
- Paths from the pathfinder (off the network) get `max(12, 2 × corner speed)` (DPM 297-300); not our case.
- Other limits on the same frame: field speed limit when on a field (DPM 289-291); within the last
  8 m before the target `clamp(limit, min(8, 2+d), max(8, 2+d))` (DPM 303-312); 10 km/h when
  `deg(|rotatedTime|) > 0.95 × deg(maxRotation)` (DPM 314-319, 600-618; note `rotatedTime` is a
  steering *time*, not an angle (Base `Wheels.lua` 1747), so this threshold is in mixed units and
  its real trigger point depends on the vehicle's steering speed [model]); 5 km/h in range of a
  load/unload trigger (DPM 331-334).

**Consequence (the core editor bug).** The speed AD allows in a curve depends only on the node
angle, so on the node spacing, never on the radius. `AdaptiveSpacing` with Target speed 50 km/h
places nodes at 0.9 × 10.2° = 9.2° per node (`TargetSpeed.maxTurnDegrees`, `AdaptiveSpacing` line 75),
whatever the radius. AD then allows about 52 km/h in **every** curve:

| Radius | Editor spacing (9.2°/node) | AD speed (corner 100 %) | Lateral accel at that speed |
|---|---|---|---|
| 8 m | 1.3 m | 52 km/h | 26 m/s² (2.6 g) |
| 10 m | 1.6 m | 52 km/h | 21 m/s² |
| 20 m | 3.2 m | 52 km/h | 10 m/s² |
| 50 m | 8.0 m | 52 km/h | 4.2 m/s² |

(numbers: AD formula above, chord spacing `s = 2R·sin(a/2)`, `a_lat = v²/R`.) No vehicle can do
the first three rows; this is the main reason for "too fast for the radius".

**Finding B: the braking window is node-count-limited.** With dense nodes, 20 nodes cover very
little road: 20 m at 1 m spacing, 40 m at 2 m. Braking from 120 to 50 km/h at 3 m/s² needs about
153 m; from 60 to 25 km/h at 2 m/s² about 57 m [model: `(v1² - v2²) / 2a`]. Even with sparse
nodes, a 2.5 t pickup at 120 km/h looks only `20 × 1 × 4 = 80 m` ahead (DPM 453-461). So a fast
vehicle on a dense or even a normal approach starts braking too late, and Finding A makes the
braking itself weak.

### 1.3 Target point (steering look-ahead)

- The look-ahead distance is **fixed per vehicle and independent of speed**:
  `min_lookAhead = AutoDrive.getMinLookaheadByVehicleType(vehicle)` (DPM 55; ADU 98-137):
  front-steered vehicle with AI steering node behind its centre: `2 ×` the longest distance from the
  AI steering node to a wheel ahead of it (≈ 2 × wheelbase, ADU 112-127), else `vehicle.size.length`;
  rear-steered 4 m; articulated 3 m (plus an offset in crab modes); never under 2 m (ADU 137).
- The `lookAheadTurning` setting (4–12 m) still exists in `Settings.lua` 374-383 but is **no longer
  read anywhere** since upstream commit 9fb84b3 (2025-09-30) replaced it with `min_lookAhead`.
  Maintainer advice about it in issue #253 is therefore obsolete for 3.0.1.4.
- `getLookAheadTarget()` (DPM 706-754): from the AI steering node, `remaining = L - distance(vehicle, current wp)`;
  it walks the polyline from the current waypoint and places the target `remaining` metres along it,
  stopping at the end or **at the first reverse link** (DPM 732), so the target never crosses a cusp.
- Waypoint switching, `isCloseToWaypoint()` (DPM 203-274): the current waypoint (or the next one)
  is "reached" within `min_distance = size.length/2 - diffZ(AI steering node)` (ADU 84-96), doubled
  above 60 km/h and tripled above 100 km/h (DPM 222-226); also when the turn from the vehicle through
  the current waypoint to the next is ≥ 135° (DPM 242-251). At a forward/reverse cusp no skipping
  is allowed (DPM 212-215). At most one waypoint advances per frame.

### 1.4 Steering law (base game Lua)

`AIVehicleUtil.driveInDirection` (Base `AIVehicleUtil.lua` 145-200):

- heading error `angle = deg(acos(lz))` to the target direction (line 150);
- `targetRotTime = maxRotTime × min(angle / steeringAngleLimit, 1)` (lines 163/166), and AD passes
  `steeringAngleLimit = deg(vehicle.maxRotation)`, or 60° when `maxRotation` is nil (DPM 339-346);
- the wheel angle is linear in `rotatedTime` (`steeringAngle = rotatedTime × rotSpeed`,
  Base `Wheels.lua` 1747-1749; `maxRotTime = rotMax / rotSpeed`, 1187-1222). So with `maxRotation`
  known, **wheel angle = heading error to the target** (a proportional law, not textbook pure pursuit);
- steering rate: `rotatedTime` moves by `dt × aiSteeringSpeed` per frame (lines 170-172); AD forces
  `aiSteeringSpeed = 0.004` per ms (DPM 52-53; base default 0.001 per ms × XML factor,
  Base `AIJobVehicle.lua` 121);
- `vehicle.maxRotation` is only set for vehicles whose steering uses the Ackermann `#rotCenter`
  set-up (Base `Wheels.lua` 1126-1155). Without it AD uses 60°, and the gain drops to `rotMax/60°`,
  so the vehicle steers **less** than the law intends (it then drifts outside, not inside) [model].
- speed: `motor:setSpeedLimit(speedLimit)` then `WheelsUtil.updateWheelsPhysics` (lines 183, 199).

[model + sim] For a front-steered vehicle with `L ≈ 2W`, this law tracks a circle almost exactly in
steady state: the target on a circle of radius R at chord L is seen at `α = asin(L/2R) ≈ W/R`,
and a bicycle with wheel angle `δ = α` turns at `R' = W/tan δ ≈ R`. The look-ahead is speed
independent, so **the tractor's own line does not depend on speed** (maintainer in issue #168:
the route is identical at 50 % and 100 % corner speed; it "only limits the speed").

### 1.5 Where "cutting inside" comes from

Kinematic simulation of the law above, flat ground, 4 m/s, wheelbase 2.8 m, max steer 40°,
straight → 90° arc → straight [sim]:

| Case | Tractor rear axle, max inside | Trailer axle (hitch 1.5 m behind rear axle, drawbar+trailer 6 m), max inside |
|---|---|---|
| R 10 m, nodes 1.6 m, L = 2W | 0.34 m | 1.61 m |
| R 10 m, nodes 4.7 m, L = 2W | 0.58 m | 1.86 m |
| R 10 m, nodes 1.6 m, L = 8 m | 1.00 m | 2.35 m |
| R 20 m, nodes 1.6 m, L = 2W | 0.17 m | 0.85 m |

So, ranked by the evidence:

1. **Trailer off-tracking** (pure geometry, any driver): a trailer on a 10 m curve runs 1.5–2 m
   inside the tractor's line. AD steers the tractor's AI steering node only; nothing in AD
   compensates the trailer (DPM 348-352). The editor's 10 m "tractor + trailer" radius is drawn
   for the tractor, so the trailer cuts inside. [sim + model]
2. **Look-ahead too long for the vehicle** (`L` > 2W, for example the `size.length` fallback,
   ADU 128-129, articulated/rear-steer constants, or a steering node not on the rear axle):
   the tractor itself cuts 0.5–1 m on a 10 m curve. [sim; which vehicles hit this: unverified]
3. **Speed**: speed does not change the kinematic line, but at 20+ m/s² lateral demand (table in
   1.2) the tyres slide; that is engine physics (C++). Finding A and B make this likely on our
   curves. A sliding vehicle usually goes *outside* [model], so speed explains "manoeuvres fail"
   and "leaves the road" better than "cuts inside".
4. Node spacing has a second-order effect (0.34 → 0.58 m at 1.6 → 4.7 m on R 10 m) [sim].

---

## 2. How AutoDrive reverses (Lua)

- A link is reverse when it goes out of A to B and B does not list A as incoming
  (`ADGraphManager:isReverseRoad`, `scripts/Manager/GraphManager.lua` 755-760). A forward→reverse
  cusp is recognised only if the turn at the cusp node is **over 100°** (DPM 854-858); there the
  vehicle must reach the node itself (no skip, DPM 212-215).
- Reverse driving is `ADSpecialDrivingModule:handleReverseDriving` (SDM 259-324). The reference
  point is the axle centre of the first wheeled implement behind the vehicle (its
  `steeringCenterNode` if any), else the vehicle's own `steeringCenterNode` ("reverse solo")
  (SDM 381-473).
- **Target = the current waypoint itself, no look-ahead along the path** (SDM 292, 333).
  A waypoint counts as reached when the reference point is within **9 m** of it with a trailer,
  `min_distance` (reverse) solo, **3 m** on the last node or at a cusp, or when it lies more than
  80° off the trailer's rear axis (SDM 356-379). With a trailer, nodes closer than 9 m are skipped
  almost at once, so the effective target is "the first node ≥ 9 m away": **curve detail under
  ~9 m is ignored when reversing with a trailer**.
- Control (SDM 475-566): a PD (the I term is reset every call, SDM 484-487) on `angleToPoint`
  (trailer rear axis vs. direction to the target) gives a wanted hitch angle clamped to ±40°
  (SDM 489-504, gains P 6, D 1400; trucks P 1, D 6.7); the tractor steers toward a point 20 m
  behind it offset by `-5 × (hitchAngle - wanted)` (SDM 505-512, 525-528); solo vehicles steer
  straight at the waypoint (SDM 531-539).
- Reverse speed `5 + 6 × clamp(5 / max(1, steer°, |hitch°|), 0, 1)` km/h, so 5–11 km/h; trucks
  3 km/h (SDM 518-523). The forward corner rules do not apply.

**Consequences for parking manoeuvres.** The reverse leg should be **straight** (or a very gentle,
long arc), at least ~9 m + rig length, and aligned with the door before the trailer enters: the PD
loop corrects heading slowly and cannot follow a tight reversing arc. The forward approach before
the cusp must bring the rig nearly straight onto the reverse axis, because the hitch angle at the
cusp is where the reverse loop starts. The cusp node needs a turn > 100° to be treated as a cusp.

---

## 3. What is Lua (reproducible) and what is engine (approximable)

| Part | Where | Reproducible? |
|---|---|---|
| Path, waypoint switching, target point | AD Lua (DPM 203-274, 706-754) | Exactly |
| Corner/near-target/field speed limits, 1-in-4 frame update | AD Lua (DPM 283-336, 453-618) | Exactly |
| AD brake command, hysteresis | AD Lua (DPM 362-371) | Exactly |
| Steering command, steering rate | Base Lua (`AIVehicleUtil.lua` 145-200) | Exactly, given `maxRotation`, `maxRotTime`, `rotSpeed` |
| Pedal smoothing, over-speed brake ramp | Base Lua (`WheelsUtil.lua` 227-276, 410-428) | Exactly |
| Gearbox, engine torque, `controlVehicle` | Engine C++ (`Motorized.lua` 2644-2647 calls the global `controlVehicle`) | Approximate: max acceleration (`motor#accelerationLimit`, default 2 m/s², `Motorized.lua` 133) |
| Brake force (`self:brake`) | Engine C++ (`WheelsUtil.lua` 471) | Approximate: calibrate a max deceleration |
| Tyre slip, sliding, load transfer, trailer push | Engine physics | Approximate: lateral-acceleration cap |
| Reverse PD, reverse node, 9 m switching | AD Lua (SDM 259-566) | Exactly, plus a kinematic trailer |

## 4. Simulator outside the game: feasible, flat ground first

**Verdict: feasible and worth it.** The parts that decide the line (target point, steering law,
waypoint switching) and the speed *command* are all Lua and can be re-implemented exactly; only the
speed *response* and tyre limits need two or three calibrated constants.

Simplest credible model (flat ground, phase 1):

- **Vehicle**: kinematic bicycle referenced at the AI steering node (rear axle for tractors),
  wheelbase `W`, max wheel angle `δmax`, steering rate from `aiSteeringSpeed = 0.004/ms` and
  `maxRotTime`; wheel angle = heading error clamped to `δmax` (section 1.4), or scaled by
  `rotMax / 60°` when `maxRotation` is nil.
- **Trailer**: one-axle kinematic trailer, hitch offset behind the reference point and hitch-to-axle
  length; enough for off-tracking forward and for the reverse loop.
- **Longitudinal**: `a = clamp(k (v_cmd - v), -b_max, a_max)` with `a_max` from `accelerationLimit`
  (default 2 m/s²) and `b_max` calibrated from a recording; `v_cmd` from the exact AD rules,
  **including the 1-in-4 frame update** at a simulated 30/60 fps, so Finding A is modelled.
- **Grip**: cap lateral acceleration at `μg` (calibrated, 3–5 m/s² is a starting guess [model]);
  above it the achieved curvature is `μg / v²` (understeer). This is the only "physics" proxy.
- **AD logic** re-implemented in Java next to `AdaptiveSpacing` (not copied): window of 20 nodes,
  `distanceToLookAhead`, `getMaxSpeedForAngle` × corner speed, `min_lookAhead`, `min_distance`,
  near-target clamp, reverse PD with 9 m / 3 m switching.

Vehicle parameters needed, and where to read them in game (all reachable from a mod's sandbox
through the vehicle object; ADGraphManager is not needed):

| Parameter | Field |
|---|---|
| Wheelbase, look-ahead | `vehicle:getAISteeringNode()`, `spec_wheels.wheels[i].repr` positions; or directly `vehicle.ad.drivePathModule.min_lookAhead` and `.min_distance` |
| Max steering | `vehicle.maxRotation` (rad, may be nil), `vehicle.maxRotTime`, `vehicle.minRotTime`, `vehicle.maxTurningRadius` (Base `Wheels.lua` 1153-1155) |
| Steering rate | `vehicle.spec_aiJobVehicle.aiSteeringSpeed` (0.004 under AD) |
| Size, mass | `vehicle.size.length/width`, `vehicle:getTotalMass(false)` |
| Engine | `vehicle.spec_motorized.motor.accelerationLimit`, `motor:getMaximumForwardSpeed()` |
| Trailer geometry | attached implement `components[1].node` and wheel positions (what SDM 381-473 does) |
| Corner speed setting | per vehicle AD setting `cornerSpeed` |

Effort estimate: forward kinematic sim with exact AD logic and unit tests, 2 days; trailer +
reverse loop, 1 day; editor integration (draw predicted tractor and trailer lines and speed
profile on a pending path), 1–2 days; calibration against recordings, 1–2 days. About **one to
1.5 weeks** in total, phase 1 flat.

## 5. Recording real trajectories in game (FarmMonitor)

FarmMonitor today exports vehicles every 2 s (`FarmMonitor.vehicleInterval = 2000`,
`FarmMonitor.lua` 12) with x, z, rot and speed (around line 1682). That is far too coarse: at
50 km/h a vehicle moves 28 m between samples, and corner cutting is a sub-metre effect.

A dedicated recorder (a separate debug mode, started and stopped by IPC command for one vehicle):

- **Rate**: every frame or a fixed 20 Hz, kept in memory and written once at stop (CSV), so the
  file I/O does not cost frame time.
- **Per sample**: game time, dt, x, y, z and heading of the AI steering node; `lastSpeedReal`
  (signed via `movingDirection`); `rotatedTime`; trailer reference point and heading (hitch angle);
  from `vehicle.ad.drivePathModule`: `currentWayPoint` index, `targetX/targetZ` (set every frame,
  DPM 348), `speedLimit`, `maxAngle` and `maxAngleSpeed` (DPM 594-595), `distanceToLookAhead`,
  `isReversing`; from `vehicle.ad.specialDrivingModule` when reversing: `reverseTarget`,
  `angleToTrailer`, `angleToPoint`.
- **Once per drive**: the waypoint list `drivePathModule.wayPoints` (each has x, y, z, id) and the
  vehicle parameters of section 4.
- **Sandbox**: all of the above are fields of `vehicle.ad` or of the vehicle, which FarmMonitor
  already reads (`vehicle.ad.stateModule`, `FarmMonitor.lua` 1823 and the AD commands around 4348).
  `ADGraphManager` is not needed because `wayPoints` carry coordinates. Reading
  `drivePathModule` fields from another mod's sandbox is [model] the same mechanism as
  `stateModule`, but not yet tested.
- **Protocol**: one test course per case (straight → arc R 10/20/30 m → straight, dense vs.
  sparse nodes; one parking manoeuvre), driven by IPC `autodrive.configure` + `startStop`, same
  vehicle, then the same course in the simulator, compare lateral error per arc length and speed
  profile. The 1-in-4 frame `speedLimit` toggling (Finding A) is visible directly in a per-frame
  `speedLimit` column.

## 6. Relief (short; modelling is a later phase)

- Speed limits, target point and waypoint switching use **X and Z only** (`angleBetween` UF 310-316;
  `vector2Length` everywhere in DPM 230, 476, 501, 719, 736). AD does **not** slow down for grades
  or before crests.
- Node Y is used in one place: `getApproachingHeightDiff()` sums Y differences from the current
  waypoint to the nodes within 20 m (DPM 564-581). The collision sensors use it off-field to
  decide whether to tilt their detection box down by 4° (`Sensors/VirtualSensors.lua` 358-363,
  `Sensors/CollSensorSplit.lua` 132-137). So **nodes far above or below the terrain can change
  obstacle detection** (false "blocked" stops or missed obstacles) [effect unverified], but not
  steering or speed.
- Grade effects (uphill acceleration, downhill speed holding, side-slope sliding) are engine physics;
  the only Lua part is the base over-speed brake that ramps up over 2 s "when driving downhill with
  a full trailer" (Base `WheelsUtil.lua` 419-423).
- Simulator: phase 1 flat. A later phase can sample the heightmap along the path and add
  `g·sin(grade)` to the longitudinal model; side slope would need the grip proxy per side.

## 7. What the editor should do

### 7.1 Normal curves

1. **Choose the node angle from a safe speed for the radius, not from a global target speed.**
   For a curve of radius R: `v_safe = min(target, sqrt(a_lat · R))` with `a_lat` ≈ 2.5 m/s² as a
   start [model, to calibrate]; node angle `a = AD⁻¹(v_safe / cornerSpeed)` (5° + 25° × (1 − (v−12)/48),
   capped at 30° → 12 km/h, ≥ 50° → 3 km/h); spacing `s = 2R·sin(a/2)`. Examples at 100 % corner
   speed: R 10 m → 18 km/h → 27° → **4.7 m** spacing (sagitta 0.27 m); R 20 m → 25 km/h → 23° → 8 m;
   R 50 m → 40 km/h → 15° → 13 m. This is the direct fix of the core bug and only changes
   `AdaptiveSpacing`/`TargetSpeed`. Below 12 km/h the only lower AD step is ≥ 50° (3 km/h); use
   the per-vehicle Corner speed setting (down to 50 %) for slow vehicles.
2. **Give AD a braking window before the curve.** Keep approach straights sparse (long links) so
   that the 20-node window spans the braking distance, and grade the angles up on the curve entry
   (an easement, angle rising over several nodes) so that the first limiting node is seen early.
   Show in the Speed view the distance at which each slow node becomes visible to AD
   (20 nodes / `distanceToLookAhead`), and warn when it is shorter than the braking distance from
   the road limit.
3. **Draw for the trailer, not only for the tractor.** For "tractor + trailer" presets either
   widen R by the off-tracking (`ΔR ≈ R − sqrt(R² − Lt² + h²)` [model]) or show the predicted
   trailer line (simulator) so the user sees what will hit the fence.

### 7.2 Reverse parking manoeuvres

1. Make the reverse leg straight and at least `9 m + rig length` long, aligned with the door
   (AD reverses with a trailer toward a node ≥ 9 m away, no path look-ahead, PD on the trailer
   axis, SDM 356-379, 475-566).
2. Make the forward leg end straight on the reverse axis for at least one rig length before the
   cusp, and keep the cusp turn > 100° so AD recognises the cusp and stops on the node (DPM 854-858).
3. Keep forward curves of the manoeuvre at the safe-speed spacing of 7.1.1 (they are normal
   forward links with the same corner rule).

### 7.3 Outside the editor

- Report Finding A upstream once the recorder confirms it (one-line fix: move the reset at DPM 286
  into the perf-frame block, or cache the computed limit). Upstream PR policy applies.
- Tell users that Corner speed is per vehicle: a pickup should run at 50–60 %.

## Open points (unverified)

- Finding A's real effect on deceleration (needs the per-frame recording).
- Which vehicles fall back to `L = size.length` or have `maxRotation = nil`.
- Base-game Lua differences between the 2025-02 mirror and patch 1.16.
- Whether `vehicle.ad.drivePathModule` fields are readable from FarmMonitor's sandbox (expected yes).
