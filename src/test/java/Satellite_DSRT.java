import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.ebpmn.generators.ExponentialGenerator;
import it.uniroma2.sel.ebpmn.generators.LognormalGenerator;
import it.uniroma2.sel.ebpmn.generators.NormalGenerator;
import it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure;
import it.uniroma2.sel.ebpmn.resources.policies.StandbyMode;
import it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure;
import it.uniroma2.sel.syssl.SimulationModel;

import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.Action;
import it.uniroma2.sel.syssl.behavior.SendAction;
import it.uniroma2.sel.syssl.behavior.control.Decide;
import it.uniroma2.sel.syssl.behavior.control.Merge;
import it.uniroma2.sel.syssl.structure.Performer;
import it.uniroma2.sel.syssl.structure.Redundant;
import it.uniroma2.sel.syssl.structure.RemoteSystem;
import it.uniroma2.sel.syssl.structure.SysMLSystem;
import java.io.IOException;

/*
 * Distributed simulation — Satellite federate.
 *
 * SysML v2 mapping:
 *   Satellite (SysMLSystem)
 *     ├── SensorArray    (Performer)
 *     ├── ProcessingUnit (Performer)
 *     └── SatelliteAntenna (Redundant — COLD standby, instantaneous switch)
 *           ├── AntennaA (Performer — active)
 *           └── AntennaB (Performer — COLD standby)
 *
 * Launch order:
 *   1. Start the RTI.
 *   2. Launch Satellite federate    (isController=true).
 *   3. Launch GroundStation federate (isController=false).
 */
public class Satellite_DSRT {

    public static void main(String[] args) {

        // --- simulation config ---
        SimulationConfig config;
        try {
            config = SimulationConfig.load(
                    "src/test/resources/simulationConfig_Satellite.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        // --- Output log setting ---
        /*try {
            java.io.File logDir = new java.io.File(config.getOutputFolder());
            logDir.mkdirs();
            System.setOut(new java.io.PrintStream(
                    new java.io.FileOutputStream("satellite_stdout.log", false)));
        } catch (java.io.FileNotFoundException e) {
            throw new RuntimeException("Cannot redirect stdout", e);
        }*/

        SimulationModel sim = new SimulationModel("SatSystem", config);

        // --- Systems ---
        SysMLSystem  satellite     = sim.addSystem("Satellite",
                new DeterministicGenerator(60*60));    //Interarrival 1 hour
        RemoteSystem groundStation = sim.addRemoteSystem("GroundStation");

        // --- Parts ---
        Performer sensorArray = new Performer("SensorArray", satellite,
                new ExponentialGenerator(1.0 / (28 * 24 * 60 * 60)), //MTTF 28 days
                new LognormalGenerator(6.9, 0.3), //MTTR 17.3 min
                TokenOnFailure.RESTART,
                QueueOnFailure.KEEP);
        satellite.addPart(sensorArray);

        Performer procUnit = new Performer("ProcessingUnit", satellite,
                new ExponentialGenerator(1.0/ (180 * 24 * 60 * 60)),  //MTTF 6 months
                new LognormalGenerator(7.6, 0.3),   //MTTR 34.8 min
                TokenOnFailure.RESTART,
                QueueOnFailure.KEEP);
        satellite.addPart(procUnit);

        Performer antennaA = new Performer("AntennaA", satellite,
                new ExponentialGenerator(1.0 / (6.2 * 24 * 60 * 60)), //MTTF 6.2 days
                new LognormalGenerator(7.45, 0.3),  //MTTR 30 min
                TokenOnFailure.RESTART,
                QueueOnFailure.KEEP);

        Performer antennaB = new Performer("AntennaB", satellite,
                new ExponentialGenerator(1.0 / (6.2 * 24 * 60 * 60)), //MTTF 6.2 days
                new LognormalGenerator(7.45, 0.3),   //MTTR 30 min
                TokenOnFailure.RESTART,
                QueueOnFailure.KEEP);

        Redundant satAntenna = new Redundant("SatelliteAntenna", satellite,
                StandbyMode.COLD, null);
        satAntenna.addAlternative(antennaA);
        satAntenna.addAlternative(antennaB);
        satellite.addPart(satAntenna);

        // --- Behavioral model ---
        Action collectData  = sensorArray.addAction("collectData",
                new ExponentialGenerator(3.5));

        SendAction transmitData = satAntenna.sendTo("transmitData",
                groundStation.addRemoteNode("receiveTelemetry"), "telemetry",
                new ExponentialGenerator(3.4));

        AcceptAction receiveCommand = satAntenna.acceptFrom("receiveCommand",
                groundStation, "command",
                new ExponentialGenerator(2.0));

        Action execCommand = procUnit.addAction("execCommand",
                new ExponentialGenerator(5.0));

        Decide check = procUnit.decide("checkValidity");
        Merge  loop  = sensorArray.merge("mergeNode");

        satellite.start()
                .then(loop)
                .then(collectData)
                .then(check);

        check.when(0.85, transmitData)
                .then(receiveCommand)
                .then(execCommand)
                .then(satellite.end());

        check.otherwise(loop);

        try {
            sim.run();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}