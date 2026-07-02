package it.uniroma2.sel.syssl.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sys-SL Subsystem: a Part structured as a series composition of subordinate Parts.
 *
 * <p>Corresponds to a SysML v2 {@code part def} whose internal decomposition
 * follows series reliability semantics: the Subsystem is unavailable if
 * <em>any</em> of its constituent Parts fails.
 *
 * <p>Maintains two parallel lists for the same set of children:
 * <ul>
 *   <li>{@code components} — the Sys-SL {@link Part} references, used for
 *       model navigation and inspection from the Sys-SL layer.</li>
 *   <li>The internal component list of the eBPMN
 *       {@link it.uniroma2.sel.ebpmn.resources.Subsystem} — used for failure
 *       propagation logic within eBPMN.</li>
 * </ul>
 * The two lists are kept in sync at construction time via
 * {@link #addPart(Part)} and never diverge afterwards. This intentional
 * redundancy is the cost of keeping the Sys-SL and eBPMN layers independent.
 *
 * <p>Supports recursive composition: a {@code Subsystem} may contain
 * {@link Performer}, other {@code Subsystem}, or {@link Redundant} Parts.
 *
 * <p>Mapping: SysML v2 structured {@code part def} → Sys-SL {@code Subsystem} →
 * eBPMN {@link it.uniroma2.sel.ebpmn.resources.Subsystem}
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see Part
 * @see Performer
 * @see Redundant
 */
public class Subsystem extends Part {

    /** The underlying eBPMN Subsystem that implements series availability semantics. */
    private final it.uniroma2.sel.ebpmn.resources.Subsystem ebpmnSubsystem;

    /** Sys-SL Part references for model navigation and inspection. */
    private final List<Part> components = new ArrayList<>();

    /**
     * Constructs a Subsystem with no initial components.
     * Add subordinate Parts via {@link #addPart(Part)}.
     *
     * @param name   Part name (matches the SysML v2 part usage name)
     * @param system the {@link SysMLSystem} that owns this Subsystem
     */
    public Subsystem(String name, SysMLSystem system) {
        super(name, system);
        this.ebpmnSubsystem = new it.uniroma2.sel.ebpmn.resources.Subsystem(
                name, system.getParticipant().getName());
        this.resource = ebpmnSubsystem;
    }

    /**
     * Adds a subordinate Part to this Subsystem (series composition).
     *
     * <p>Registers the Part at both the Sys-SL level (for model navigation)
     * and the eBPMN level (for failure propagation). Supports recursive
     * composition: {@code part} may be a {@link Performer}, another
     * {@link Subsystem}, or a {@link Redundant}.
     *
     * @param part the subordinate Part to add
     * @return {@code this} for fluent chaining
     */
    public Subsystem addPart(Part part) {
        components.add(part);
        ebpmnSubsystem.addComponent(part.getResource());
        return this;
    }

    /**
     * Returns an unmodifiable view of the Sys-SL Part components of this Subsystem.
     * For eBPMN-level access use the underlying eBPMN Subsystem directly.
     *
     * @return unmodifiable list of subordinate Parts
     */
    public List<Part> getComponents() {
        return Collections.unmodifiableList(components);
    }
}