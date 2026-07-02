package it.uniroma2.sel.syssl.structure;

import java.util.HashMap;
import java.util.Map;

import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.RemoteNode;

/**
 * Sys-SL RemoteSystem: corresponds to a SysML v2 {@code part def} that belongs
 * to another HLA federate in a distributed simulation.
 *
 * <p>Provides a transparent proxy interface for inter-federate communication:
 * the modeler calls {@link #addRemoteNode(String)} to obtain a
 * {@link RemoteNode} proxy, then passes it to
 * {@link Part#sendTo(String, RemoteNode, String,
 * it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator)}
 * exactly as if the target were a local {@link SysMLSystem}. To switch from
 * distributed to local simulation, replace the {@code RemoteSystem} reference
 * with a local {@code SysMLSystem} reference — the rest of the model is
 * identical.
 *
 * <p><b>HLA routing mechanism:</b> when a {@link it.uniroma2.sel.syssl.behavior.SendAction}
 * fires against a {@link RemoteNode} proxy, the eBPMN HLA adapter publishes
 * an HLA interaction carrying:
 * <ul>
 *   <li>{@code targetEntity} — the remote federate name (e.g. {@code "GroundStation"})</li>
 *   <li>{@code targetNode} — the accept node name (e.g. {@code "receiveTelemetry"})</li>
 * </ul>
 * The receiving federate's {@code FederateAmbassador} resolves the target node
 * by name within its own process and delivers the message to the corresponding
 * {@link it.uniroma2.sel.syssl.behavior.AcceptAction}.
 *
 * <p><b>Note:</b> the underlying {@link Participant}{@code (name, false)} is
 * never added to the {@link it.uniroma2.sel.ebpmn.bpmn.Collaboration}, because
 * the engine would otherwise attempt to call {@code getStartNode()} on it,
 * throwing an {@code IndexOutOfBoundsException} since the remote participant
 * has no local process nodes.
 *
 * <p>Mapping: SysML v2 remote {@code part def} → Sys-SL {@code RemoteSystem} →
 * eBPMN {@link RemoteNode} (per accept node)
 *
 * @author Paolo Bocciarelli, Andrea D'Ambrogio
 * @version 1.0-SNAPSHOT
 * @see Part#sendTo(String, RemoteNode, String,
 *      it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator)
 * @see RemoteNode
 */
public class RemoteSystem {

    /** Placeholder participant carrying the remote federate name. Never added to the Collaboration. */
    private final Participant participant;

    /**
     * Cache of {@link RemoteNode} proxies, one per named accept node in the remote federate.
     * Proxies are created on first access and reused on subsequent calls.
     */
    private final Map<String, RemoteNode> remoteNodeList = new HashMap<>();

    /**
     * Constructs a RemoteSystem representing the named remote federate.
     *
     * @param name the remote federate name — must match the {@link Participant} name
     *             used by the remote federate (e.g. {@code "GroundStation"})
     */
    public RemoteSystem(String name) {
        this.participant = new Participant(name, false);
    }

    /**
     * Returns a {@link RemoteNode} proxy targeting the named accept node in
     * this remote federate. Proxies are cached — multiple calls with the same
     * {@code nodeName} return the same instance.
     *
     * <p>{@code nodeName} must exactly match the name used by the remote
     * federate's {@link Part#acceptFrom(String, SysMLSystem, String,
     * it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator)}.
     *
     * @param nodeName the accept node name in the remote federate
     * @return the {@link RemoteNode} proxy for that node
     */
    public RemoteNode addRemoteNode(String nodeName) {
        return remoteNodeList.computeIfAbsent(nodeName,
                n -> new RemoteNode(n, participant));
    }

    /**
     * Returns the name of the remote federate represented by this RemoteSystem.
     *
     * @return the remote federate name
     */
    public String getName() {
        return participant.getName();
    }

    /**
     * Returns the placeholder {@link Participant} carrying the remote federate name.
     * Exposed for completeness — this participant must NOT be added to the
     * {@link it.uniroma2.sel.ebpmn.bpmn.Collaboration}.
     *
     * @return the placeholder participant
     */
    public Participant getParticipant() {
        return participant;
    }
}