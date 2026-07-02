package it.uniroma2.sel.syssl.behavior;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.tasks.SendTask;
import it.uniroma2.sel.ebpmn.exceptions.BPMNException;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.resources.Resource;

/**
 * Sys-SL SendAction: corresponds to a SysML v2 send action usage.
 *
 * Extends eBPMN SendTask — models the act of sending a message as an
 * action with a duration (service time) executed by a Part (resource).
 * The action can fail if the associated Part is unavailable.
 *
 * This corrects the previous implementation based on
 * IntermediateMessageThrowEvent, which modeled send as an instantaneous
 * event — semantically incorrect with respect to SysML v2.
 *
 * Mapping: SysML v2 send action usage → Sys-SL SendAction → eBPMN SendTask
 */
public class SendAction extends SendTask implements SysAction {

    /**
     * @param name            node name
     * @param p               owning participant
     * @param serviceTimeGen  service time distribution (e.g. transmission time)
     */
    public SendAction(String name, Participant p, RandomVariableGenerator serviceTimeGen) {
        super(name, p, serviceTimeGen);
    }

    @Override
    public <T extends FlowNode> T then(T target) {
        try {
            this.addOutGoingEdge(target);
        } catch (BPMNException e) {
            throw new RuntimeException("Error wiring SendAction '" + this.getName()
                    + "' -> '" + target.getName() + "': " + e.getMessage(), e);
        }
        return target;
    }

    @Override
    public void addResource(Resource r) {
        super.addResource(r);
    }
}
