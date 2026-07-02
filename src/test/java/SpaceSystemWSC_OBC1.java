import java.io.IOException;

import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.ebpmn.generators.ExponentialGenerator;
import it.uniroma2.sel.ebpmn.generators.LognormalGenerator;
import it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure;
import it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure;
import it.uniroma2.sel.syssl.SimulationModel;
import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.Action;
import it.uniroma2.sel.syssl.behavior.SendAction;
import it.uniroma2.sel.syssl.behavior.control.Decide;
import it.uniroma2.sel.syssl.behavior.control.Merge;
import it.uniroma2.sel.syssl.structure.Performer;
import it.uniroma2.sel.syssl.structure.SysMLSystem;

/*
 * Sys-SL simulation of the Space System case study from:
 *
 *   Bocciarelli & D'Ambrogio, "Exploring SysML v2 Capabilities for
 *   Simulation-based V&V in MBSE", WSC 2026.
 *
 * SysML v2 structure:
 *   SpaceSystem
 *     ├── Satellite
 *     │     └── OBC  (On-Board Computer)
 *     │           ├── collectData     (action)
 *     │           ├── encodeTelemetry (action)
 *     │           ├── sendTelemetry   (send action → GroundStation)
 *     │           ├── receiveCommand  (accept action ← GroundStation)
 *     │           ├── executeCommand  (action)
 *     │           ├── logAnomaly      (action)
 *     │           ├── evalData        (decide)
 *     │           └── mergeNode       (merge)
 *     └── GroundStation
 *           └── Antenna
 *                 ├── receiveTelemetry (accept action ← Satellite)
 *                 ├── processData      (action)
 *                 └── sendCommand      (send action → Satellite)
 *
 * Process flow (Satellite / OBC):
 *
 *   start → mergeNode → collectData → evalData
 *                ↑                0.1  │    │  0.9
 *                │                     │    ▼
 *                │                     │   encodeTelemetry → sendTlm → receiveCmd → executeCmd → end
 *                └──────── logAnomaly ←─
 *
 *   Semantics:
 *     - Data collected; if valid (p=0.8): encode, transmit, wait for command,
 *       execute command, terminate.
 *     - If invalid (p=0.2): log anomaly and repeat data collection.
 *
 * Process flow (GroundStation / Antenna):
 *   start → receiveTlm → processData → sendCmd → end
 *
 * Time unit: seconds.
 * MTTF/MTTR parameters are expressed in seconds.
 *
 * To switch to distributed simulation, replace:
 *   SysMLSystem groundStation = sim.addSystem("GroundStation");
 * with:
 *   RemoteSystem groundStation = sim.addRemoteSystem("GroundStation");
 * and run the GroundStation process as a separate HLA federate.
 */
public class SpaceSystemWSC_OBC1 {

    public static void main(String[] args) {

        SimulationConfig config;
        try {
            config = SimulationConfig.load("src/test/resources/simulationConfig_SpaceSystem.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        java.lang.System.out.println(config.toString());

        // --- Output log setting ---
        try {
            java.io.File logDir = new java.io.File(config.getOutputFolder());
            logDir.mkdirs();
            System.setOut(new java.io.PrintStream(
                    new java.io.FileOutputStream(config.getOutputFolder() + "spacesystem_stdout.log", false)));
        } catch (java.io.FileNotFoundException e) {
            throw new RuntimeException("Cannot redirect stdout", e);
        }

        // -----------------------------------------------------------------------
        // Top-level model
        // -----------------------------------------------------------------------
        SimulationModel sim = new SimulationModel("SpaceSystem", config);

        // -----------------------------------------------------------------------
        // Systems
        // -----------------------------------------------------------------------
        SysMLSystem satellite     = sim.addSystem("Satellite", new DeterministicGenerator(60));
        SysMLSystem groundStation = sim.addSystem("GroundStation", new DeterministicGenerator(1));

        // -----------------------------------------------------------------------
        // Components
        //
        // OBC:    MTTF ~ Lognormal(mu=100h, sigma=2h)
        //         MTTR ~ Exponential(lambda=1/2h)
        // -----------------------------------------------------------------------
        Performer obc = new Performer("OBC", satellite,
                new LognormalGenerator(100*3600, 2*3600),
                new ExponentialGenerator(1.0 / (2*3600)),
                TokenOnFailure.DELAY,
                QueueOnFailure.KEEP);
        satellite.addPart(obc);

        Performer antenna = new Performer("Antenna", groundStation);
        groundStation.addPart(antenna);

        // -----------------------------------------------------------------------
        // AcceptActions — must be registered BEFORE the corresponding sendTo()
        // -----------------------------------------------------------------------

        // Antenna receives telemetry from OBC
        AcceptAction receiveTlm = antenna.acceptFrom("receiveTelemetry", "tlmData",
                new LognormalGenerator(0.5, 0.1));

        // OBC receives commands from Antenna
        AcceptAction receiveCmd = obc.acceptFrom("receiveCommand", "cmdData",
                new LognormalGenerator(0.4, 0.1));

        // -----------------------------------------------------------------------
        // Actions (service times in seconds)
        // -----------------------------------------------------------------------
        Action collectData     = obc.addAction("collectData",     new LognormalGenerator(2.5,  0.3));
        Action encodeTelemetry = obc.addAction("encodeTelemetry", new LognormalGenerator(2.1,  0.5));
        Action executeCommand  = obc.addAction("executeCommand",  new LognormalGenerator(1.0,  0.2));
        Action logAnomaly      = obc.addAction("logAnomaly",      new LognormalGenerator(0.6,  0.2));
        Action processData     = antenna.addAction("processData", new LognormalGenerator(0.5,  0.1));

        // -----------------------------------------------------------------------
        // SendActions
        // -----------------------------------------------------------------------
        SendAction sendTlm = obc.sendTo("sendTelemetry", antenna, "tlmData",
                new LognormalGenerator(1.1, 0.2));
        SendAction sendCmd = antenna.sendTo("sendCommand", obc, "cmdData",
                new LognormalGenerator(0.5, 0.1));

        // -----------------------------------------------------------------------
        // Gateways
        // -----------------------------------------------------------------------
        Decide evalData  = obc.decide("evalData");
        Merge  mergeNode = obc.merge("mergeNode");

        // -----------------------------------------------------------------------
        // Process flow — Satellite / OBC
        // -----------------------------------------------------------------------
        satellite.start().then(mergeNode);
        mergeNode.then(collectData).then(evalData);

        evalData.when(0.9, encodeTelemetry)
                .then(sendTlm)
                .then(receiveCmd)
                .then(executeCommand)
                .then(satellite.end());

        evalData.otherwise(logAnomaly)
                .then(mergeNode);

        // -----------------------------------------------------------------------
        // Process flow — GroundStation / Antenna
        // -----------------------------------------------------------------------
        groundStation.start()
                .then(receiveTlm)
                .then(processData)
                .then(sendCmd)
                .then(groundStation.end());

        // -----------------------------------------------------------------------
        // Run
        // -----------------------------------------------------------------------
        try {
            sim.run();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
