import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.ebpmn.generators.ExponentialGenerator;
import it.uniroma2.sel.ebpmn.generators.LognormalGenerator;
import it.uniroma2.sel.ebpmn.generators.NormalGenerator;
import it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure;
import it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure;
import it.uniroma2.sel.syssl.SimulationModel;
import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.Action;
import it.uniroma2.sel.syssl.behavior.SendAction;
import it.uniroma2.sel.syssl.structure.Performer;
import it.uniroma2.sel.syssl.structure.RemoteSystem;
import it.uniroma2.sel.syssl.structure.SysMLSystem;
import java.io.IOException;

/*
 * Distributed simulation — GroundStation federate.
 *
 * SysML v2 mapping:
 *   GroundStation (SysMLSystem)
 *     ├── GSAntenna      (Performer)
 *     └── MissionControl (Performer)
 *
 *
 * Launch order:
 *   1. Start the RTI.
 *   2. Launch Satellite federate    (isController=true).
 *   3. Launch GroundStation federate (isController=false).
 *
 */
public class GroundStation_DSRT {

    public static void main(String[] args) {

        // --- simulation config ---
        SimulationConfig config;
        try {
            config = SimulationConfig.load(
                    "src/test/resources/simulationConfig_GroundStation.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        // --- Output log setting ---
        /*try {
            java.io.File logDir = new java.io.File(config.getOutputFolder());
            logDir.mkdirs();
            System.setOut(new java.io.PrintStream(
                    new java.io.FileOutputStream("groundstation_stdout.log", false)));
        } catch (java.io.FileNotFoundException e) {
            throw new RuntimeException("Cannot redirect stdout", e);
        }*/

        SimulationModel sim = new SimulationModel("SatSystem", config);

        // --- Systems ---
        RemoteSystem satellite     = sim.addRemoteSystem("Satellite");
        SysMLSystem  groundStation = sim.addSystem("GroundStation", new DeterministicGenerator(1.0));

        // --- Parts ---
        Performer gsAntenna = new Performer("GSAntenna", groundStation,
                new ExponentialGenerator(1.0 / (365 * 24 * 60 * 60)),   ///MTTF 12 months
                new LognormalGenerator(10.91, 0.3), ///MTTR 16 hours
                TokenOnFailure.RESTART,
                QueueOnFailure.KEEP);
        groundStation.addPart(gsAntenna);

        Performer missionControl = new Performer("MissionControl", groundStation,
                new ExponentialGenerator(1.0 / (365 * 24 * 60 * 60)),   ///MTTF 12 months
                new LognormalGenerator(10.22, 0.3), ///MTTR 8 hours
                TokenOnFailure.RESTART,
                QueueOnFailure.KEEP);
        groundStation.addPart(missionControl);

        // --- Behavioral model ---

        AcceptAction receive = gsAntenna.acceptFrom("receiveTelemetry",
                satellite, "telemetry",
                new ExponentialGenerator(1.0));

        Action process = missionControl.addAction("processTelemetry",
                new ExponentialGenerator(0.5));

        SendAction respond = gsAntenna.sendTo("sendCommand",
                satellite.addRemoteNode("receiveCommand"), "command",
                new ExponentialGenerator(1.1));

        groundStation.start()
                .then(receive)
                .then(process)
                .then(respond)
                .then(groundStation.end());

        try {
            sim.run();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}