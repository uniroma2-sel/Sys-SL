package it.uniroma2.sel.syssl.behavior;

import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.tasks.Task;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.resources.Resource;

/**
 * Sys-SL Action: corresponds to a SysML v2 action usage executed by a Part.
 *
 * <p>Extends eBPMN {@link Task} and implements {@link SysAction}, providing
 * the standard service-time execution model inherited from {@code Task} and
 * the fluent {@code then()} control flow wiring inherited from {@link Sequenceable}
 * via {@code SysAction}.
 *
 * <p><b>Reliability</b>: failure and repair behaviour is fully delegated to the
 * underlying {@link it.uniroma2.sel.ebpmn.resources.Performer} resource.
 * When the Performer fails mid-service, it raises a
 * {@link it.uniroma2.sel.ebpmn.events.ResourceFailureEvent} that is handled
 * asynchronously by the event engine — Action does not need to implement any
 * failure logic itself. The token-in-service fate is governed by the
 * {@link it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure} policy
 * configured on the Performer, and queue management on repair is governed by
 * {@link it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure}.
 *
 * <p>This design supersedes the previous approach in which Action sampled MTTF
 * and MTTR synchronously inside {@code processToken()} — that mechanism was
 * inconsistent with the event-driven failure model introduced in the eBPMN
 * resource refactoring and has been removed.
 *
 * <p>Mapping: SysML v2 {@code action usage} → Sys-SL {@code Action} → eBPMN {@link Task}
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see SysAction
 * @see Sequenceable
 * @see it.uniroma2.sel.ebpmn.resources.Performer
 */
public class Action extends Task implements SysAction {

    /**
     * Constructs an Action node.
     *
     * @param name           node name (matches the SysML v2 action usage name)
     * @param p              owning participant
     * @param serviceTimeGen service time distribution sampled once per token arrival
     */
    public Action(String name, Participant p, RandomVariableGenerator serviceTimeGen) {
        super(name, p, serviceTimeGen);
    }

    /**
     * Assigns the eBPMN Resource underlying the Sys-SL Part that executes this action.
     * Delegates to {@link Task#addResource(Resource)} which registers the bidirectional
     * link between the Task and the Resource needed for failure/repair notification.
     *
     * @param r the resource to assign
     */
    @Override
    public void addResource(Resource r) {
        super.addResource(r);
    }
}