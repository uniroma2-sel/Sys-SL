package it.uniroma2.sel.syssl.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.resources.policies.StandbyMode;

/**
 * Sys-SL Redundant: a Part that models a group of redundant alternative Parts.
 *
 * <p>Corresponds to a SysML v2 {@code part def} annotated with
 * {@code @RedundantComponent}, which specifies the standby policy as an
 * architectural property of the physical system. The Redundant is unavailable
 * only when <em>all</em> of its alternatives have failed simultaneously.
 *
 * <p>One alternative is active at a time; the others are in standby according
 * to the configured {@link StandbyMode}:
 * <ul>
 *   <li>{@link StandbyMode#HOT} — standby alternatives continue to accumulate
 *       failures while inactive.</li>
 *   <li>{@link StandbyMode#COLD} — standby alternatives are powered off and
 *       cannot fail until activated.</li>
 * </ul>
 *
 * <p>An optional {@code switchTimeGenerator} models the delay required to
 * activate a backup alternative. During the switchover the Redundant is
 * temporarily unavailable even if a functioning alternative exists. A
 * {@code null} generator means instantaneous switchover.
 *
 * <p>Maintains two parallel lists for the same set of alternatives:
 * <ul>
 *   <li>{@code alternatives} — the Sys-SL {@link Part} references, for model
 *       navigation and inspection from the Sys-SL layer.</li>
 *   <li>The internal alternatives list of the eBPMN
 *       {@link it.uniroma2.sel.ebpmn.resources.Broker} — for failover logic
 *       within eBPMN.</li>
 * </ul>
 * The two lists are kept in sync at construction time via
 * {@link #addAlternative(Part)} and never diverge afterwards.
 *
 * <p>Supports recursive composition: alternatives may be {@link Performer},
 * {@link Subsystem}, or other {@link Redundant} Parts.
 *
 * <p>Mapping: SysML v2 redundant {@code part def} → Sys-SL {@code Redundant} →
 * eBPMN {@link it.uniroma2.sel.ebpmn.resources.Broker}
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see Part
 * @see StandbyMode
 * @see it.uniroma2.sel.ebpmn.resources.Broker
 */
public class Redundant extends Part {

    /** The underlying eBPMN Broker that implements parallel availability semantics. */
    private final it.uniroma2.sel.ebpmn.resources.Broker ebpmnBroker;

    /** Sys-SL Part references for model navigation and inspection. */
    private final List<Part> alternatives = new ArrayList<>();

    /**
     * Full constructor: specify standby mode and switchover time generator.
     *
     * @param name                Part name (matches the SysML v2 part usage name)
     * @param system              the {@link SysMLSystem} that owns this Redundant
     * @param standbyMode         standby policy for inactive alternatives
     * @param switchTimeGenerator switchover delay generator ({@code null} = instantaneous)
     */
    public Redundant(String name, SysMLSystem system,
                     StandbyMode standbyMode,
                     RandomVariableGenerator switchTimeGenerator) {
        super(name, system);
        this.ebpmnBroker = new it.uniroma2.sel.ebpmn.resources.Broker(
                name, system.getParticipant().getName(), standbyMode, switchTimeGenerator);
        this.resource = ebpmnBroker;
    }

    /**
     * Constructor with standby mode and instantaneous switchover.
     *
     * @param name        Part name
     * @param system      the {@link SysMLSystem} that owns this Redundant
     * @param standbyMode standby policy for inactive alternatives
     */
    public Redundant(String name, SysMLSystem system, StandbyMode standbyMode) {
        super(name, system);
        this.ebpmnBroker = new it.uniroma2.sel.ebpmn.resources.Broker(
                name, system.getParticipant().getName(), standbyMode);
        this.resource = ebpmnBroker;
    }

    /**
     * Convenience constructor: HOT standby, instantaneous switchover.
     *
     * @param name   Part name
     * @param system the {@link SysMLSystem} that owns this Redundant
     */
    public Redundant(String name, SysMLSystem system) {
        super(name, system);
        this.ebpmnBroker = new it.uniroma2.sel.ebpmn.resources.Broker(
                name, system.getParticipant().getName(), StandbyMode.HOT);
        this.resource = ebpmnBroker;
    }

    /**
     * Adds an alternative Part to the redundant group.
     *
     * <p>The first Part added becomes the initially active alternative.
     * Subsequent Parts are placed in the standby mode configured at
     * construction time. Supports recursive composition: {@code part}
     * may be a {@link Performer}, {@link Subsystem}, or another
     * {@link Redundant}.
     *
     * <p>Registers the Part at both the Sys-SL level (for model navigation)
     * and the eBPMN level (for failover logic).
     *
     * @param part the alternative Part to add
     * @return {@code this} for fluent chaining
     */
    public Redundant addAlternative(Part part) {
        alternatives.add(part);
        ebpmnBroker.addAlternative(part.getResource());
        return this;
    }

    /**
     * Returns an unmodifiable view of the Sys-SL Part alternatives of this
     * Redundant group. The first element is the initially active alternative;
     * subsequent elements are in standby.
     * For eBPMN-level access use the underlying eBPMN Broker directly.
     *
     * @return unmodifiable list of alternative Parts
     */
    public List<Part> getAlternatives() {
        return Collections.unmodifiableList(alternatives);
    }
}