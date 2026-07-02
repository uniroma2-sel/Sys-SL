package it.uniroma2.sel.syssl.behavior;

import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;

/**
 * Sys-SL Start: entry point of a SysMLSystem's process flow.
 *
 * <p>Extends eBPMN {@link it.uniroma2.sel.ebpmn.bpmn.events.Start} (referenced
 * via fully qualified name to avoid ambiguity with this package) and implements
 * {@link Sequenceable} to expose the fluent {@code then()} API for wiring the
 * first node of the process flow inline:
 * <pre>
 *   satellite.start()
 *       .then(mergeNode)
 *       .then(collectData)
 *       ...
 * </pre>
 *
 * <p>Start nodes are created internally by
 * {@link it.uniroma2.sel.syssl.structure.SysMLSystem} and retrieved via
 * {@code SysMLSystem.start()} — they should not be instantiated directly
 * by the modeler.
 *
 * <p>Mapping: implicit start of SysML v2 action flow →
 * Sys-SL {@code Start} → eBPMN {@link it.uniroma2.sel.ebpmn.bpmn.events.Start}
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see Sequenceable
 * @see it.uniroma2.sel.syssl.structure.SysMLSystem
 */
public class Start extends it.uniroma2.sel.ebpmn.bpmn.events.Start implements Sequenceable {

    /**
     * Constructs a Start node.
     *
     * @param name    node name
     * @param p       owning participant
     * @param gen     inter-arrival time generator (Exponential for Poisson arrivals)
     * @param nTokens total number of tokens to inject into the process flow
     */
    public Start(String name, Participant p, RandomVariableGenerator gen, int nTokens) {
        super(name, p, gen, nTokens);
    }
}