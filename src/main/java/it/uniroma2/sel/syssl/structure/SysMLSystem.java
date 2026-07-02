package it.uniroma2.sel.syssl.structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.events.End;
import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;
import it.uniroma2.sel.ebpmn.generators.DeterministicGenerator;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.Start;

/**
 * Sys-SL SysMLSystem: corresponds to a SysML v2 second-level {@code part def}
 * that represents an autonomous system entity (e.g. {@code Satellite},
 * {@code GroundStation}).
 *
 * <p>Named {@code SysMLSystem} rather than {@code System} to avoid shadowing
 * {@link java.lang.System}.
 *
 * <p>Wraps an eBPMN {@link Participant}{@code (name, true)} — a local,
 * autonomous participant with its own process flow executed by the
 * {@link it.uniroma2.sel.ebpmn.engine.ExecutionEngine}.
 *
 * <p><b>Part registration:</b> top-level Parts ({@link Performer},
 * {@link Subsystem}, {@link Redundant}) are registered via {@link #addPart(Part)}.
 * The caller constructs the Part first and then passes it to {@code addPart} —
 * this uniform pattern supports arbitrary nesting without requiring factory
 * methods for each Part type.
 *
 * <p><b>End node lifecycle:</b> the eBPMN engine identifies the End node as
 * the last {@link it.uniroma2.sel.ebpmn.bpmn.FlowNode} in the participant's
 * process list. The End node is created lazily on the first call to
 * {@link #end()} or {@link #ensureEnd()}, which occurs during or after the
 * fluent wiring phase — guaranteeing that End is always the last element.
 *
 * <p><b>Message registry:</b> {@link AcceptAction} nodes registered via
 * {@link Part#acceptFrom(String, SysMLSystem, String, RandomVariableGenerator)}
 * are stored here so that
 * {@link Part#sendTo(String, SysMLSystem, String, RandomVariableGenerator)}
 * can resolve them by label at model construction time.
 *
 * <p>Mapping: SysML v2 second-level {@code part def} → Sys-SL {@code SysMLSystem}
 * → eBPMN {@link Participant}{@code (name, true)}
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see Part
 * @see SysSimulation
 * @see RemoteSystem
 */
public class SysMLSystem {

    /** The underlying eBPMN Participant representing this autonomous system. */
    private final Participant participant;

    /** Entry point of this system's process flow. */
    private final Start start;

    /** Name of the End node (derived from the system name). */
    private final String endName;

    /**
     * End node — lazily initialised on the first call to {@link #end()} or
     * {@link #ensureEnd()} to guarantee it is the last FlowNode in the
     * participant's process list.
     */
    private End end = null;

    /** Top-level Parts owned by this SysMLSystem. */
    private final List<Part> parts = new ArrayList<>();

    /**
     * System-level message registry: maps message labels to {@link AcceptAction}
     * nodes for inter-system message routing.
     * Populated by {@link Part#acceptFrom(String, SysMLSystem, String, RandomVariableGenerator)}.
     * Queried by {@link Part#sendTo(String, SysMLSystem, String, RandomVariableGenerator)}.
     */
    private final Map<String, AcceptAction> messageRegistry = new HashMap<>();

    // -------------------------------------------------------------------------
    // Constructors
    // -------------------------------------------------------------------------

    /**
     * Creates a SysMLSystem with a deterministic inter-arrival time of zero:
     * all tokens are injected simultaneously at simulation time 0.
     *
     * @param name   system name (matches the SysML v2 part usage name)
     * @param config simulation configuration (number of tokens, duration, etc.)
     */
    public SysMLSystem(String name, SimulationConfig config) {
        this(name, config, new DeterministicGenerator(0));
    }

    /**
     * Creates a SysMLSystem with a custom inter-arrival time generator.
     *
     * @param name        system name
     * @param config      simulation configuration
     * @param interarrival inter-arrival time generator (e.g. {@link
     *                    it.uniroma2.sel.ebpmn.generators.ExponentialGenerator}
     *                    for Poisson arrivals)
     */
    public SysMLSystem(String name, SimulationConfig config,
                       RandomVariableGenerator interarrival) {
        this.participant = new Participant(name, true);
        this.endName     = "End_" + name;
        this.start = new Start("Start_" + name, participant,
                interarrival, config.getNumberOfTokens());
    }

    // -------------------------------------------------------------------------
    // Process entry and exit points
    // -------------------------------------------------------------------------

    /**
     * Returns the {@link Start} node — the entry point for the fluent
     * process-flow wiring API.
     *
     * @return the Start node of this system's process
     */
    public Start start() {
        return start;
    }

    /**
     * Returns the {@link End} node, creating it lazily on the first call.
     * The End node is always the last {@link it.uniroma2.sel.ebpmn.bpmn.FlowNode}
     * in the participant's process list.
     *
     * @return the End node of this system's process
     */
    public End end() {
        if (end == null) {
            end = new End(endName, participant);
        }
        return end;
    }

    /**
     * Ensures the {@link End} node exists, creating it if not yet done.
     * Called by {@link SysSimulation#run()} before starting the engine so that
     * every {@code SysMLSystem} has a valid End node even when {@link #end()}
     * was never called explicitly (e.g. in cyclic process flows that loop back
     * via a {@link it.uniroma2.sel.syssl.behavior.control.Merge} node).
     */
    public void ensureEnd() {
        end();
    }

    // -------------------------------------------------------------------------
    // Part registration
    // -------------------------------------------------------------------------

    /**
     * Registers a top-level Part ({@link Performer}, {@link Subsystem}, or
     * {@link Redundant}) with this SysMLSystem.
     *
     * <p>The caller constructs the Part first and then passes it here.
     * Nested Parts inside a {@link Subsystem} or {@link Redundant} are
     * registered on those objects directly via {@link Subsystem#addPart(Part)}
     * or {@link Redundant#addAlternative(Part)}.
     *
     * @param <T>  the concrete Part type
     * @param part the Part to register
     * @return {@code part} (for fluent chaining if desired)
     */
    public <T extends Part> T addPart(T part) {
        parts.add(part);
        return part;
    }

    // -------------------------------------------------------------------------
    // Message registry
    // -------------------------------------------------------------------------

    /**
     * Registers an {@link AcceptAction} under the given message label.
     * Package-private — called internally by
     * {@link Part#acceptFrom(String, SysMLSystem, String, RandomVariableGenerator)}.
     *
     * @param label  the message label under which the AcceptAction is registered
     * @param accept the AcceptAction to register
     */
    void registerAcceptAction(String label, AcceptAction accept) {
        messageRegistry.put(label, accept);
    }

    /**
     * Returns the {@link AcceptAction} registered under the given message label,
     * or {@code null} if none exists.
     * Used by {@link Part#sendTo(String, SysMLSystem, String, RandomVariableGenerator)}.
     *
     * @param msgLabel the message label to look up
     * @return the registered {@link AcceptAction}, or {@code null}
     */
    public AcceptAction getAcceptAction(String msgLabel) {
        return messageRegistry.get(msgLabel);
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    /**
     * Returns the underlying eBPMN {@link Participant} representing this system.
     *
     * @return the eBPMN Participant
     */
    public Participant getParticipant() { return participant; }

    /**
     * Returns the list of top-level Parts registered with this SysMLSystem.
     *
     * @return the mutable list of top-level Parts
     */
    public List<Part> getParts()        { return parts; }

    /**
     * Returns the name of this SysMLSystem, which matches the underlying
     * eBPMN Participant name.
     *
     * @return the system name
     */
    public String getName()             { return participant.getName(); }
}