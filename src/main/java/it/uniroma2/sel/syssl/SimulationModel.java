package it.uniroma2.sel.syssl;

import java.util.ArrayList;
import java.util.List;

import it.uniroma2.sel.ebpmn.bpmn.Collaboration;
import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.engine.ExecutionEngine;
import it.uniroma2.sel.ebpmn.exceptions.PastEventException;
import it.uniroma2.sel.ebpmn.exceptions.UnexpectedEvent;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.logger.CSVLogger;
import it.uniroma2.sel.syssl.structure.RemoteSystem;
import it.uniroma2.sel.syssl.structure.SysMLSystem;

/**
 * Top-level facade for a Sys-SL simulation model.
 *
 * Corresponds to the top-level SysML v2 part def (e.g. SpaceSystem).
 * Wraps eBPMN Collaboration and ExecutionEngine.
 *
 * Usage:
 *   SimulationModel sim = new SimulationModel("SpaceSystem", config);
 *   SysMLSystem satellite = sim.addSystem("Satellite");
 *   ...
 *   sim.run();
 */
public class SimulationModel {

    private final String name;
    private final SimulationConfig config;
    private final Collaboration collaboration;
    private final ExecutionEngine engine;

    // All local SysMLSystems — needed to call ensureEnd() before run()
    private final List<SysMLSystem> systems = new ArrayList<>();

    public SimulationModel(String name, SimulationConfig config) {
        this.name          = name;
        this.config        = config;
        this.collaboration = new Collaboration(name);
        this.engine        = ExecutionEngine.initialize(config);
    }

    // -------------------------------------------------------------------------
    // System factory methods
    // -------------------------------------------------------------------------

    /**
     * Adds a local SysMLSystem (autonomous participant with its own process).
     * A default CSV logger named "<systemName>.csv" is attached automatically.
     */
    public SysMLSystem addSystem(String systemName) {
        SysMLSystem sys = new SysMLSystem(systemName, config);
        collaboration.addParticipant(sys.getParticipant());
        engine.setLogger(systemName, new CSVLogger(systemName + ".csv"));
        systems.add(sys);
        return sys;
    }

    /**
     * Adds a local SysMLSystem with a custom interarrival time generator.
     */
    public SysMLSystem addSystem(String systemName, RandomVariableGenerator interarrival) {
        SysMLSystem sys = new SysMLSystem(systemName, config, interarrival);
        collaboration.addParticipant(sys.getParticipant());
        //engine.setLogger(systemName, new CSVLogger(systemName + ".csv"));
        systems.add(sys);
        return sys;
    }

    /**
     * Returns a RemoteSystem proxy for a participant in another HLA federate.
     * The remote participant is NOT added to the local Collaboration.
     */
    public RemoteSystem addRemoteSystem(String systemName) {
        return new RemoteSystem(systemName);
    }

    // -------------------------------------------------------------------------
    // Logger management
    // -------------------------------------------------------------------------

    /**
     * Overrides the CSV logger for the named system.
     * Call this after addSystem() if you want a custom log file path.
     */
    public void setLogger(String systemName, CSVLogger log) {
        engine.setLogger(systemName, log);
    }

    // -------------------------------------------------------------------------
    // Run
    // -------------------------------------------------------------------------

    /**
     * Finalises the model and starts the simulation.
     *
     * Before running, calls ensureEnd() on all registered SysMLSystems so
     * that every participant has a valid End node even if end() was never
     * called explicitly (e.g. in infinite-loop flows that loop back via Merge).
     */
    public void run() throws PastEventException, UnexpectedEvent {
        for (SysMLSystem sys : systems) {
            sys.ensureEnd();
        }
        engine.setModel(collaboration);
        engine.run();
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    public String getName()             { return name; }
    public SimulationConfig getConfig() { return config; }
}
