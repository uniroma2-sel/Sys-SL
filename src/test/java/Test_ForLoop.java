import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.syssl.SimulationModel;
import it.uniroma2.sel.syssl.behavior.Action;
import it.uniroma2.sel.syssl.behavior.control.ForLoop;
import it.uniroma2.sel.syssl.structure.Performer;
import it.uniroma2.sel.syssl.structure.SysMLSystem;

import java.io.IOException;

/**
 * Minimal ForLoop example.
 *
 * Process flow:
 *
 *   start → a → [loop entry] → b → c → [loop exit] ×5 → d → end
 *
 * Each token executes action a once, then repeats (b, c) exactly 5 times,
 * then executes d once before ending.
 *
 * Expected total service time per token (all deterministic):
 *   a(2) + 5 × (b(3) + c(1)) + d(4) = 2 + 20 + 4 = 26 seconds
 */
public class Test_ForLoop {

    public static void main(String[] args) {

        // -----------------------------------------------------------------------
        // Configuration
        // -----------------------------------------------------------------------
        SimulationConfig config;
        try {
            config = SimulationConfig.load("src/test/resources/Test_ForLoop.json");
        } catch (IOException e) {
            throw new RuntimeException("Cannot load simulation config", e);
        }

        // -----------------------------------------------------------------------
        // Model
        // -----------------------------------------------------------------------
        SimulationModel sim = new SimulationModel("ForLoopTest", config);

        // One system, one performer (no failures — pure control-flow test)
        SysMLSystem system = sim.addSystem("System", new DeterministicGenerator(1));
        Performer worker   = new Performer("Worker", system);
        system.addPart(worker);

        // -----------------------------------------------------------------------
        // Actions
        // service times are deterministic so the log is easy to verify manually
        // -----------------------------------------------------------------------
        Action a = worker.addAction("a", new DeterministicGenerator(2));  // runs once before the loop
        Action b = worker.addAction("b", new DeterministicGenerator(3));  // loop body — step 1
        Action c = worker.addAction("c", new DeterministicGenerator(1));  // loop body — step 2
        Action d = worker.addAction("d", new DeterministicGenerator(4));  // runs once after the loop

        // -----------------------------------------------------------------------
        // ForLoop — repeat body (b, c) exactly 5 times
        // -----------------------------------------------------------------------
        ForLoop loop = worker.forLoop("loop", 5);

        // -----------------------------------------------------------------------
        // Process flow
        //
        //   start → a → loop.entry (Merge)
        //                   ↓
        //                   b → c → loop.exit (LoopExit)
        //                               ↓ (iterations 1-4: back to entry)
        //                               ↓ (iteration 5: forward to d)
        //                   d → end
        // -----------------------------------------------------------------------
        system.start()
              .then(a)
              .then(loop.entry())
              .then(b)
              .then(c)
              .then(loop.exit());

        loop.then(d)
            .then(system.end());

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
