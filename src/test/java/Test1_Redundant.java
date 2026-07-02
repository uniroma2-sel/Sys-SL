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
import it.uniroma2.sel.syssl.structure.Redundant;
import it.uniroma2.sel.syssl.structure.SysMLSystem;

import java.io.IOException;

/*
 * Test of redundant structured resource:
 *
 */
public class Test1_Redundant {

    public static void main(String[] args) {

        SimulationConfig config;
        try {
            config = SimulationConfig.load("src/test/resources/Test1.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        System.out.println(config.toString());

        // --- Output log setting ---
        /*try {
            java.io.File logDir = new java.io.File(config.getOutputFolder());
            logDir.mkdirs();
            System.setOut(new java.io.PrintStream(
                    new java.io.FileOutputStream(config.getOutputFolder() + "spacesystem_stdout.log", false)));
        } catch (java.io.FileNotFoundException e) {
            throw new RuntimeException("Cannot redirect stdout", e);
        }*/

        // -----------------------------------------------------------------------
        // Top-level model
        // -----------------------------------------------------------------------
        SimulationModel sim = new SimulationModel("Test1", config);

        // -----------------------------------------------------------------------
        // Systems
        // -----------------------------------------------------------------------
        SysMLSystem satellite     = sim.addSystem("Satellite", new DeterministicGenerator(1));


        // -----------------------------------------------------------------------
        // Components
        //
        // OBC:    MTTF ~ Lognormal(mu=110h, sigma=2h)
        //         MTTR ~ Exponential(lambda=1/2.5h)
        // -----------------------------------------------------------------------
        Performer obc1 = new Performer("OBC1", satellite,
                new DeterministicGenerator(18),
                new DeterministicGenerator(6));

        Performer obc2 = new Performer("OBC2", satellite,
                new DeterministicGenerator(18),
                new DeterministicGenerator(6));

        Performer antenna = new Performer("Antenna", satellite);

        Redundant obc = new Redundant("OBC", satellite);
        obc.addAlternative(obc1);
        obc.addAlternative(obc2);

        satellite.addPart(obc);
        satellite.addPart(antenna);

        // -----------------------------------------------------------------------
        // Actions (service times in seconds)
        // -----------------------------------------------------------------------
        Action act1     = obc.addAction("Action1",     new DeterministicGenerator(5));
        Action act2 = antenna.addAction("Action2", new DeterministicGenerator(3));




        // -----------------------------------------------------------------------
        // Process flow —
        // -----------------------------------------------------------------------
        satellite.start().then(act1)
                .then(act2)
                .then(satellite.end());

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
