package SkyWatchCaseStudy {
    doc /*
     * SkyWatch - case study for simulation-based V&V.
     *
     * During a surveillance shift the ground control station (GCS) raises
     * alarms; for each alarm it sends a mission to the drone. The drone serves
     * the missions one at a time: it takes off, visits the waypoints of the
     * mission (at each of them it flies to the waypoint, focuses the camera and
     * takes a picture), flies back to the base and sends a report to the GCS.
     * After a fixed number of missions the drone waits for the battery swap,
     * which is performed by a human operator of the ground crew. The operator
     * is not part of the drone: drone, GCS and operator are parts of the
     * mission context.
     *
     * The drone is a variation point with two variants, which differ in the
     * allocation of the redundancy:
     *   - DualAntennaDrone : redundant radio link, single camera;
     *   - DualCameraDrone  : single antenna, redundant camera (heavier, hence
     *                        slower in flight).
     * A configuration selects one variant; each configuration is the subject
     * of a dedicated verification case against the same requirements.
     *
     * All the times in the simulation annotations are expressed in seconds.
     */

    private import ScalarValues::*;

    // ================================================================
    // Requirements
    // ================================================================
    package Requirements {
        private import MissionContext::*;

        requirement def ShiftRequirement {
            subject system : SkyWatchSystem;
            attribute shiftDuration :> ISQ::duration = 4 [SI::h];
        }

        requirement <REQ1> responseTimeReq : ShiftRequirement {
            doc /* An alarm raised during the shift shall be served (the
                 * mission report shall be received by the GCS) within the
                 * maximum response time with at least the minimum
                 * probability. */
            attribute maxResponseTime :> ISQ::duration = 15 [SI::min];
            attribute minProbability  : Real = 0.85;
        }

        requirement <REQ2> cameraAvailabilityReq : ShiftRequirement {
            doc /* At the end of the shift at least one camera shall be
                 * operational with at least the minimum probability. */
            attribute minProbability : Real = 0.99;
        }
    }

    // ================================================================
    // System model - structure and behavior
    // ================================================================
    package SystemModel {
        private import SimulationMetadata::*;

        attribute def Waypoint {
            attribute x :> ISQ::length;
            attribute y :> ISQ::length;
        }

        item def MissionCommand {
            attribute waypoints      : Waypoint[1..*] ordered;
            attribute cruiseAltitude :> ISQ::altitude;
        }
        item def MissionReport;

        port def LinkPort {
            out item command : MissionCommand;
            in  item report  : MissionReport;
        }

        // ---- components ----
        part def Antenna;
        part def AntennaModule {
            doc /* Redundant radio link: two antennas. */
            part antenna1 : Antenna;
            part antenna2 : Antenna;
        }
        metadata antennaRedundancy : RedundantComponent about AntennaModule {
            standbyMode = StandbyKind::HOT;     // both antennas active
        }

        part def Camera;
        part def CameraModule {
            doc /* Redundant camera: primary and backup. */
            part primary : Camera;
            part backup  : Camera;
        }
        metadata cameraRedundancy : RedundantComponent about CameraModule {
            standbyMode = StandbyKind::COLD;    // the backup is powered off until it is activated
        }

        part def FlightController {
            doc /* The drone can fly only if both the autopilot and the radio
                 * link are available. */
            part autopilot;
            part link {
                doc /* Radio link between the drone and the GCS, typed by the variants. */
            }
        }

        part def Operator {
            doc /* Human operator of the ground crew. */
        }

        // ---- drone: common structure and behavior of the variants ----
        part def Drone {
            port radioPort : ~LinkPort;
            attribute climbRate          :> ISQ::speed = 5.0 [SI::'m/s'];
            attribute missionsPerBattery : Integer = 3;

            part flightController : FlightController {
                perform droneBehavior.acceptMission;
                perform droneBehavior.takeOff;
                perform droneBehavior.flyToWaypoint;
                perform droneBehavior.flyHome;
                perform droneBehavior.sendReport;
            }
            part camera {
                doc /* Imaging payload of the drone, typed by the variants. */
                perform droneBehavior.focus;
                perform droneBehavior.shoot;
            }

            action droneBehavior {
                action acceptMission accept mission : MissionCommand via radioPort;
                action takeOff {
                    doc /* Climb to the cruise altitude of the mission:
                         * duration = cruiseAltitude / climbRate (plus wind effects). */
                }
                action flyToWaypoint;
                action focus;
                action shoot;
                action flyHome;
                action sendReport send new MissionReport() via radioPort;
                action swapBattery;     // performed by an external entity, allocated in the mission context

                first start;
                // missions are served one at a time, for the whole shift
                then loop {
                    // missions flown with one battery
                    for m : Integer in 1..missionsPerBattery {
                        perform acceptMission;
                        then perform takeOff;
                        // scan of the waypoints of the mission, in order
                        then for wp : Waypoint in acceptMission.mission.waypoints {
                            perform flyToWaypoint;
                            then perform focus;
                            then perform shoot;
                        }
                        then perform flyHome;
                        then perform sendReport;
                    }
                    then perform swapBattery;
                }
            }
        }

        // ---- design alternative A ----
        part def DualAntennaDrone :> Drone {
            doc /* Redundant radio link (two antennas), single camera. */
            part :>> flightController {
                part :>> link : AntennaModule;
            }
            part :>> camera : Camera;
        }

        // ---- design alternative B ----
        part def DualCameraDrone :> Drone {
            doc /* Single antenna, redundant camera (primary and backup).
                 * The second camera increases the weight of the drone, hence
                 * the flight actions are redefined to be annotated with
                 * longer durations. */
            part :>> flightController {
                part :>> link : Antenna;
            }
            part :>> camera : CameraModule;

            action :>> droneBehavior {
                action :>> takeOff;
                action :>> flyToWaypoint;
                action :>> flyHome;
            }
        }

        // ---- ground control station ----
        part def GroundControlStation {
            port radioPort : LinkPort;

            perform gcsBehavior.sendMission;
            perform gcsBehavior.receiveReport;

            action gcsBehavior {
                doc /* Each execution serves one alarm. */
                in item mission : MissionCommand;          // provided by the user (6 waypoints)
                first start;
                then action sendMission send mission via radioPort;
                then action receiveReport accept MissionReport via radioPort;
                then done;
            }
        }
    }

    // ================================================================
    // Mission context - operational context, use cases and configurations
    // ================================================================
    package MissionContext {
        private import Requirements::*;
        private import SystemModel::*;

        // ---- mission context: the drone is a variation point ----
        part def SkyWatchSystem {
            doc /* Top-level part: the mission context, made of the drone, the
                 * GCS and the operator. */
            satisfy Requirements::responseTimeReq;
            satisfy Requirements::cameraAvailabilityReq;

            variation part skyWatch : Drone {
                variant part dualAntenna : DualAntennaDrone;
                variant part dualCamera  : DualCameraDrone;
            }
            part gcs      : GroundControlStation;
            part operator : Operator {
                perform skyWatch.droneBehavior.swapBattery;   // the operator swaps the battery of the drone
            }

            interface radioLink connect skyWatch.radioPort to gcs.radioPort;

            use case surveillance {
                subject = skyWatch;
                actor gcs = SkyWatchSystem::gcs;
                objective {
                    doc /* On each alarm the GCS commands a mission: the drone
                         * flies over the waypoints, takes pictures, returns to
                         * the base and reports. */
                }
            }
            use case batterySwap {
                subject = skyWatch;
                actor operator = SkyWatchSystem::operator;
                objective {
                    doc /* The operator replaces the battery of the drone, so
                         * that the drone can fly the next missions. */
                }
            }
        }

        // ---- configurations: each one selects a variant of the drone ----
        part dualAntennaConfig : SkyWatchSystem {
            part :>> skyWatch = skyWatch::dualAntenna;
        }
        part dualCameraConfig : SkyWatchSystem {
            part :>> skyWatch = skyWatch::dualCamera;
        }
    }

    package Views {
    private import StandardViewDefinitions::*;
    private import SystemModel::*;

    view droneBehaviorView : ActionFlowView {
        doc /* Behavior of the drone: sequence of actions of a mission. */
        expose Drone::droneBehavior;
        expose Drone::droneBehavior::**;
    }
}

    // ================================================================
    // Verification cases and simulation annotations
    // ================================================================
    package VerificationCases {
        private import SimulationMetadata::*;
        private import SystemModel::*;
        private import MissionContext::*;
        private import Requirements::*;

        // ---- verification cases: one for each configuration ----
        verification dualAntennaVC {
            subject system = dualAntennaConfig;
            objective {
                doc /* Verify by simulation the response time and the camera
                     * availability of the dual-antenna alternative. */
                verify Requirements::responseTimeReq;
                verify Requirements::cameraAvailabilityReq;
            }
        }

        verification dualCameraVC {
            subject system = dualCameraConfig;
            objective {
                doc /* Verify by simulation the response time and the camera
                     * availability of the dual-camera alternative. */
                verify Requirements::responseTimeReq;
                verify Requirements::cameraAvailabilityReq;
            }
        }

        // ---- simulation configuration: shift of 4 h, plus 1 h to complete the missions in progress ----
        metadata dualAntennaSimCfg : SimulationConfig about dualAntennaVC {
            mode           = SimulationModeKind::DISTRIBUTED;
            federationName = "SkyWatchFederation";
            simEngine      = "eBPMN";
            replications   = 500;
            duration       = 18000.0;
            timeUnit       = TimeUnitKind::seconds;
            precision      = 3;
            seed           = 1000;
            rtiHostName    = "localhost";
            rtiPortNumber  = 8989;
            outputFolder   = "output/skywatch/dualantenna/";
        }
        metadata dualCameraSimCfg : SimulationConfig about dualCameraVC {
            mode           = SimulationModeKind::DISTRIBUTED;
            federationName = "SkyWatchFederation";
            simEngine      = "eBPMN";
            replications   = 500;
            duration       = 18000.0;
            timeUnit       = TimeUnitKind::seconds;
            precision      = 3;
            seed           = 1000;              // same base seed: common random numbers
            rtiHostName    = "localhost";
            rtiPortNumber  = 8989;
            outputFolder   = "output/skywatch/dualcamera/";
        }

        // ---- simulated systems, executed as HLA federates (the operator is not a simulated system) ----
        metadata gcsFederate : Federate about SkyWatchSystem::gcs {
            federateName       = "GCS";
            lookahead          = 0.1;
            isController       = true;
            generateCode       = false;
            numberOfTokens     = 100;           // alarms
            interarrivalPDF    = "Exponential";
            interarrivalParams = "mean=1800.0";   // one alarm every 30 min on average
        }
        metadata dualAntennaFederate : Federate about SkyWatchSystem::skyWatch::dualAntenna {
            federateName       = "SkyWatch";
            lookahead          = 0.1;
            isController       = false;
            generateCode       = true;
            numberOfTokens     = 1;             // a single token cycles over the missions
        }
        metadata dualCameraFederate : Federate about SkyWatchSystem::skyWatch::dualCamera {
            federateName       = "SkyWatch";
            lookahead          = 0.1;
            isController       = false;
            generateCode       = true;
            numberOfTokens     = 1;             // a single token cycles over the missions
        }

        // ---- performance: drone actions (common to both alternatives) ----
        metadata acceptMissionCfg : ActionPerformanceConfig about Drone::droneBehavior::acceptMission {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=0.5";
        }
        metadata takeOffCfg : ActionPerformanceConfig about Drone::droneBehavior::takeOff {
            // mu = cruiseAltitude / climbRate = 100 m / 5 m/s
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=20.0";
        }
        metadata flyToWaypointCfg : ActionPerformanceConfig about Drone::droneBehavior::flyToWaypoint {
            serviceTimePDF    = "LogNormal";
            serviceTimeParams = "mean=60.0,std=10.0";
        }
        metadata focusCfg : ActionPerformanceConfig about Drone::droneBehavior::focus {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=1.5";
        }
        metadata shootCfg : ActionPerformanceConfig about Drone::droneBehavior::shoot {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=0.2";
        }
        metadata flyHomeCfg : ActionPerformanceConfig about Drone::droneBehavior::flyHome {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=60.0";
        }
        metadata sendReportCfg : ActionPerformanceConfig about Drone::droneBehavior::sendReport {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=0.5";
        }
        metadata swapBatteryCfg : ActionPerformanceConfig about Drone::droneBehavior::swapBattery {
            serviceTimePDF    = "LogNormal";
            serviceTimeParams = "mean=120.0,std=30.0";
        }

        // ---- performance: flight actions of the dual-camera drone (5% slower, heavier payload) ----
        metadata dualCameraTakeOffCfg : ActionPerformanceConfig about DualCameraDrone::droneBehavior::takeOff {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=21.0";
        }
        metadata dualCameraFlyToWaypointCfg : ActionPerformanceConfig about DualCameraDrone::droneBehavior::flyToWaypoint {
            serviceTimePDF    = "LogNormal";
            serviceTimeParams = "mean=63.0,std=10.5";
        }
        metadata dualCameraFlyHomeCfg : ActionPerformanceConfig about DualCameraDrone::droneBehavior::flyHome {
            serviceTimePDF    = "Exponential";
            serviceTimeParams = "mean=63.0";
        }

        // ---- performance: GCS actions ----
        metadata sendMissionCfg : ActionPerformanceConfig about GroundControlStation::gcsBehavior::sendMission {
            serviceTimePDF    = "Deterministic";
            serviceTimeParams = "value=0.1";
        }
        metadata receiveReportCfg : ActionPerformanceConfig about GroundControlStation::gcsBehavior::receiveReport {
            serviceTimePDF    = "Deterministic";
            serviceTimeParams = "value=0.1";
        }

        // ---- reliability ----
        // flight controller: series composition, the autopilot never fails
        metadata flightControllerCfg : PartReliabilityConfig about FlightController {
            tokenOnFailure = TokenPolicy::DELAY;
            queueOnFailure = QueuePolicy::KEEP;
        }
        // antenna: link loss with MTTF = 15 min, link restored with MTTR = 120 s
        metadata antennaCfg : PartReliabilityConfig about Antenna {
            mttfPDF    = "Exponential";
            mttfParams = "mean=900.0";
            mttrPDF    = "LogNormal";
            mttrParams = "mean=120.0,std=60.0";
        }
        // camera: MTTF = 100 h, no repair during the shift
        metadata cameraCfg : PartReliabilityConfig about Camera {
            mttfPDF        = "Exponential";
            mttfParams     = "mean=360000.0";
            tokenOnFailure = TokenPolicy::DELAY;   // applied when the camera is not redundant
            queueOnFailure = QueuePolicy::KEEP;
        }
        // camera module: switchover to the backup camera
        metadata cameraModuleCfg : PartReliabilityConfig about CameraModule {
            tokenOnFailure   = TokenPolicy::DELAY;
            queueOnFailure   = QueuePolicy::KEEP;
            switchTimePDF    = "Normal";
            switchTimeParams = "mu=10.0,sigma=1.0";
        }
    }
}
