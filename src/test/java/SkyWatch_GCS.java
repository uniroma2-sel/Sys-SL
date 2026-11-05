import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.ebpmn.generators.ExponentialGenerator;
import it.uniroma2.sel.ebpmn.logger.CSVLogger;
import it.uniroma2.sel.syssl.SimulationArgs;
import it.uniroma2.sel.syssl.SimulationModel;
import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.SendAction;
import it.uniroma2.sel.syssl.structure.Performer;
import it.uniroma2.sel.syssl.structure.RemoteSystem;
import it.uniroma2.sel.syssl.structure.SysMLSystem;

import java.io.IOException;

/*
 * Distributed simulation - GCS federate for the verification case missionTimeVC.
 * Federate metadata: generateCode = false, isController = true.
 */
public class SkyWatch_GCS {

    public static void main(String[] args) {

        // --- Simulation configuration ---
        SimulationConfig config;
        try {
            config = SimulationArgs.load(args,
                    "src/test/resources/simulationConfig_GCS.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        SimulationModel sim = new SimulationModel("SkyWatchSystem", config);

        // --- Systems  ---
        // each token is an alarm: exponential interarrival, mean 30 min
        SysMLSystem  gcs      = sim.addSystem("GCS",
                new ExponentialGenerator(1.0 / (30.0 * 60)));
        sim.setLogger("GCS", new CSVLogger(config.getOutputFolder() + "gcs.csv"));
        RemoteSystem skyWatch = sim.addRemoteSystem("SkyWatch");

        // --- Parts ---
        Performer gcsPerformer = new Performer("gcs", gcs);
        gcs.addPart(gcsPerformer);

        // --- Behavioral model ---
        AcceptAction receiveReport = gcsPerformer.acceptFrom("receiveReport",
                skyWatch, "MissionReport",
                new DeterministicGenerator(0.1));

        SendAction sendMission = gcsPerformer.sendTo("sendMission",
                skyWatch.addRemoteNode("acceptMission"), "MissionCommand",
                new DeterministicGenerator(0.1));

        // --- Successions ---
        gcs.start()
                .then(sendMission)
                .then(receiveReport)
                .then(gcs.end());

        // --- Run ---
        try {
            sim.run();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}