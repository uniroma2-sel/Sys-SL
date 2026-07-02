package it.uniroma2.sel.syssl.structure;

import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure;
import it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure;

/**
 * Sys-SL Performer: an atomic Part that directly executes actions.
 *
 * <p>Corresponds to a SysML v2 {@code part def} that is not further decomposed
 * into subordinate parts. Maps to an eBPMN
 * {@link it.uniroma2.sel.ebpmn.resources.Performer}, which implements an
 * event-driven failure and repair cycle governed by MTTF and MTTR distributions.
 *
 * <p>Two constructors are provided:
 * <ul>
 *   <li>Full constructor — includes MTTF/MTTR generators and failure policies
 *       for reliability modeling.</li>
 *   <li>Convenience constructor — no failure modeling; the Performer is always
 *       available.</li>
 * </ul>
 *
 * <p><b>Note:</b> the eBPMN class is referenced via its fully qualified name
 * ({@code it.uniroma2.sel.ebpmn.resources.Performer}) to avoid a name clash
 * with this class ({@code it.uniroma2.sel.syssl.structure.Performer}).
 *
 * <p>Mapping: SysML v2 atomic {@code part def} → Sys-SL {@code Performer} →
 * eBPMN {@link it.uniroma2.sel.ebpmn.resources.Performer}
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see Part
 * @see it.uniroma2.sel.ebpmn.resources.Performer
 */
public class Performer extends Part {

    /**
     * Full constructor with failure and repair modeling.
     *
     * @param name           Part name (matches the SysML v2 part usage name)
     * @param system         the {@link SysMLSystem} that owns this Performer
     * @param mttfGenerator  Mean Time To Failure generator ({@code null} disables failures)
     * @param mttrGenerator  Mean Time To Repair generator
     * @param tokenOnFailure policy governing the token in service when a failure occurs
     * @param queueOnFailure policy governing queued tokens when the Performer repairs
     */
    public Performer(String name, SysMLSystem system,
                     RandomVariableGenerator mttfGenerator,
                     RandomVariableGenerator mttrGenerator,
                     TokenOnFailure tokenOnFailure,
                     QueueOnFailure queueOnFailure) {
        this(name, system, mttfGenerator, mttrGenerator);
        resource.setTokenOnFailure(tokenOnFailure);
        resource.setQueueOnFailure(queueOnFailure);
    }

    /**
     * Constructor with failure/repair modeling and default failure policies:
     * - TokenOnFailure -> DELAY;
     * - QueueOnFailure -> KEEP;
     * @param name           Part name (matches the SysML v2 part usage name)
     * @param system         the {@link SysMLSystem} that owns this Performer
     * @param mttfGenerator  Mean Time To Failure generator ({@code null} disables failures)
     * @param mttrGenerator  Mean Time To Repair generator
     */
    public Performer(String name, SysMLSystem system,
                     RandomVariableGenerator mttfGenerator,
                     RandomVariableGenerator mttrGenerator) {
        super(name, system);
        this.resource = new it.uniroma2.sel.ebpmn.resources.Performer(
                name, system.getParticipant().getName(),
                mttfGenerator, mttrGenerator);
    }

    /**
     * Convenience constructor without failure modeling.
     * The Performer is always available and never fails.
     *
     * @param name        Part name
     * @param system      the {@link SysMLSystem} that owns this Performer
     *
     */
    public Performer(String name, SysMLSystem system) {
        super(name, system);
        this.resource = new it.uniroma2.sel.ebpmn.resources.Performer(
                name, system.getParticipant().getName());
    }
}