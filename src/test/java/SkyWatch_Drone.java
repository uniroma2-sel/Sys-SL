import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.ebpmn.generators.ExponentialGenerator;
import it.uniroma2.sel.ebpmn.generators.LognormalGenerator;
import it.uniroma2.sel.ebpmn.generators.NormalGenerator;
import it.uniroma2.sel.ebpmn.logger.CSVLogger;
import it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure;
import it.uniroma2.sel.ebpmn.resources.policies.StandbyMode;
import it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure;
import it.uniroma2.sel.syssl.SimulationArgs;
import it.uniroma2.sel.syssl.SimulationModel;
import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.Action;
import it.uniroma2.sel.syssl.behavior.SendAction;
import it.uniroma2.sel.syssl.behavior.control.ForLoop;
import it.uniroma2.sel.syssl.behavior.control.Merge;
import it.uniroma2.sel.syssl.structure.Performer;
import it.uniroma2.sel.syssl.structure.Redundant;
import it.uniroma2.sel.syssl.structure.RemoteSystem;
import it.uniroma2.sel.syssl.structure.Subsystem;
import it.uniroma2.sel.syssl.structure.SysMLSystem;

import java.io.IOException;

/*
 * Distributed simulation - SkyWatch federate for the verification case missionTimeVC.
 * Federate metadata: generateCode = true, isController = false.
 */
public class SkyWatch_Drone {

    /** MANUAL REFINEMENT: number of iterations of the loop over mission.waypoints. */
    private static final int NUMBER_OF_WAYPOINTS = 10;

    public static void main(String[] args) {

        // --- Simulation configuration ---
        SimulationConfig config;
        try {
            config = SimulationArgs.load(args,
                    "src/test/resources/simulationConfig_SkyWatch.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        SimulationModel sim = new SimulationModel("SkyWatchSystem", config);

        // --- Systems ---
        // a single token (numberOfTokens = 1) cycles over the missions: the interarrival is not used
        SysMLSystem  skyWatch = sim.addSystem("SkyWatch",
                new DeterministicGenerator(1.0));
        RemoteSystem gcs      = sim.addRemoteSystem("GCS");
        sim.setLogger("SkyWatch", new CSVLogger(config.getOutputFolder() + "skyWatch.csv"));

        // --- Parts ---
        // flightController : Subsystem (series) of autopilot and antenna.
        // If the antenna fails (link lost), the subsystem is unavailable and the drone waits (DELAY).
        // Policies are set on the subsystem: the policies of the child Performers are ignored.
        Performer autopilot = new Performer("autopilot", skyWatch);       // no failures
        Performer antenna   = new Performer("antenna", skyWatch,
                new ExponentialGenerator(1.0 / (30.0 * 60)),               // MTTF: mean 30 min
                new LognormalGenerator(120.0, 60.0));                      // MTTR: mean 120 s, std 60 s

        Subsystem flightController = new Subsystem("flightController", skyWatch);
        flightController.addPart(autopilot);
        flightController.addPart(antenna);
        flightController.setTokenOnFailure(TokenOnFailure.DELAY);
        flightController.setQueueOnFailure(QueueOnFailure.KEEP);
        skyWatch.addPart(flightController);

        // camera : Redundant of two cameras (visible and infrared).
        // MTTF: mean 8 h; MTTR = null: a failed camera is not repaired during the shift.
        // Policies are set on the redundant part: the policies of the child Performers are ignored.
        Performer primary = new Performer("primary", skyWatch,
                new ExponentialGenerator(1.0 / (8.0 * 60 * 60)),
                null);
        Performer backup  = new Performer("backup", skyWatch,
                new ExponentialGenerator(1.0 / (8.0 * 60 * 60)),
                null);

        // ---- ALTERNATIVE 1: COLD standby, switch time Normal(mean 10 s, std 1 s) ----
        Redundant camera = new Redundant("camera", skyWatch, StandbyMode.COLD,
                new NormalGenerator(10.0, 1.0));

        // ---- ALTERNATIVE 2: HOT standby, instantaneous switch ----
        // Redundant camera = new Redundant("camera", skyWatch, StandbyMode.HOT, null);

        camera.addAlternative(primary);
        camera.addAlternative(backup);
        camera.setTokenOnFailure(TokenOnFailure.DELAY);
        camera.setQueueOnFailure(QueueOnFailure.KEEP);
        skyWatch.addPart(camera);

        // --- Behavioral model ---
        // missions are served one at a time: after sendReport the token returns to missionLoop
        Merge missionLoop = flightController.merge("missionLoop");

        AcceptAction acceptMission = flightController.acceptFrom("acceptMission",
                gcs, "MissionCommand",
                new ExponentialGenerator(1.0 / 0.5));                      // mean 0.5 s

        Action takeOff = flightController.addAction("takeOff",
                new ExponentialGenerator(1.0 / 20.0));                     // mean 20 s

        // for loop over the waypoints: the number of iterations is completed in the manual refinement
        ForLoop waypointLoop = flightController.forLoop("waypointLoop", NUMBER_OF_WAYPOINTS);

        Action flyToWaypoint = flightController.addAction("flyToWaypoint",
                new LognormalGenerator(90.0, 15.0));                       // mean 90 s, std 15 s
        Action focus = camera.addAction("focus",
                new ExponentialGenerator(1.0 / 1.5));                      // mean 1.5 s
        Action shoot = camera.addAction("shoot",
                new ExponentialGenerator(1.0 / 0.2));                      // mean 0.2 s

        Action flyHome = flightController.addAction("flyHome",
                new ExponentialGenerator(1.0 / 60.0));                     // mean 60 s

        SendAction sendReport = flightController.sendTo("sendReport",
                gcs.addRemoteNode("receiveReport"), "MissionReport",
                new ExponentialGenerator(1.0 / 0.5));                      // mean 0.5 s

        // --- Successions ---
        skyWatch.start()
                .then(missionLoop)
                .then(acceptMission)
                .then(takeOff)
                .then(waypointLoop.entry())
                .then(flyToWaypoint)
                .then(focus)
                .then(shoot)
                .then(waypointLoop.exit());

        waypointLoop.then(flyHome)
                .then(sendReport)
                .then(missionLoop);

        // --- Run ---
        try {
            sim.run();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}