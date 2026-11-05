package it.uniroma2.sel.syssl.structure;

import java.util.HashMap;
import java.util.Map;

import it.uniroma2.sel.ebpmn.bpmn.RemoteNode;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.resources.Resource;
import it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure;
import it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure;
import it.uniroma2.sel.syssl.behavior.AcceptAction;
import it.uniroma2.sel.syssl.behavior.Action;
import it.uniroma2.sel.syssl.behavior.OnCompleted;
import it.uniroma2.sel.syssl.behavior.SendAction;
import it.uniroma2.sel.syssl.behavior.control.Decide;
import it.uniroma2.sel.syssl.behavior.control.Fork;
import it.uniroma2.sel.syssl.behavior.control.ForLoop;
import it.uniroma2.sel.syssl.behavior.control.Join;
import it.uniroma2.sel.syssl.behavior.control.Merge;
import it.uniroma2.sel.syssl.behavior.control.WhileLoop;

/**
 * Abstract base class for all Sys-SL structural elements corresponding to
 * SysML v2 {@code part def} constructs.
 *
 * <p>As stated in the SysML v2 specification (§7, p.16), SysML does not
 * introduce specific constructs for "component", "subsystem", or similar
 * entities — everything is a {@code Part}. Sys-SL follows this principle
 * and introduces three concrete specializations as domain-specific terminology:
 * {@link Performer} (atomic), {@link Subsystem} (series composition), and
 * {@link Redundant} (parallel/redundant composition).
 *
 * <p>Each {@code Part} holds a reference to the underlying eBPMN
 * {@link Resource} that implements its availability and failure semantics.
 * This follows the composition-over-inheritance principle: {@code Part} is
 * not a {@code Resource} but <em>contains</em> one, keeping the Sys-SL and
 * eBPMN layers cleanly separated.
 *
 * <p>{@code Part} also acts as a factory for behavioral nodes
 * ({@link Action}, {@link SendAction}, {@link AcceptAction}) and control
 * nodes ({@link Decide}, {@link Merge}, {@link Fork}, {@link Join}),
 * automatically associating each created node with this Part's resource
 * and participant.
 *
 *
 * @author Paolo Bocciarelli
 * @version 1.0-SNAPSHOT
 * @see Performer
 * @see Subsystem
 * @see Redundant
 * @see SysMLSystem
 */
public abstract class Part {

    /** Human-readable name matching the SysML v2 part usage name. */
    private final String name;

    /** The SysMLSystem that owns this Part. */
    private final SysMLSystem system;

    /**
     * The underlying eBPMN Resource that implements availability and failure
     * semantics for this Part. Set by concrete subclass constructors.
     */
    protected Resource resource;

    /**
     * Part-level accept registry: maps message labels to {@link AcceptAction}
     * nodes for Part-to-Part (intra-system) message routing.
     * Populated by {@link #acceptFrom(String, String, RandomVariableGenerator)}.
     */
    private final Map<String, AcceptAction> acceptRegistry = new HashMap<>();

    /**
     * Constructs a Part with the given name and owning system.
     *
     * @param name   Part name (matches the SysML v2 part usage name)
     * @param system the {@link SysMLSystem} that owns this Part
     */
    protected Part(String name, SysMLSystem system) {
        this.name   = name;
        this.system = system;
    }

    /** Returns the name of this Part. */
    public String getName()        { return name; }

    /** Returns the {@link SysMLSystem} that owns this Part. */
    public SysMLSystem getSystem() { return system; }

    /**
     * Returns the underlying eBPMN {@link Resource} that implements the
     * availability and failure semantics of this Part.
     *
     * @return the eBPMN Resource backing this Part
     */
    public Resource getResource()  { return resource; }

    //-------------------------------------------------------------------------
    // Policy setter methods to specify how token in service and token queue are
    // handled when the part fails
    //-------------------------------------------------------------------------

    /**
     * Sets the policy governing the token currently in service when this Part's
     * resource fails. Delegates to the underlying eBPMN {@link it.uniroma2.sel.ebpmn.resources.Resource}.
     *
     * <p>For composite Parts ({@link Subsystem}, {@link Redundant}), this policy
     * applies to the root resource registered in the {@link it.uniroma2.sel.syssl.behavior.Action}
     * and is the only one considered by the eBPMN engine. Policies set on child
     * {@link Performer}s inside a composite are ignored.
     *
     * <p>Default: {@link it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure#DELAY}.
     *
     * @param policy the token-on-failure policy to apply
     * @return {@code this} for fluent chaining
     */
    public Part setTokenOnFailure(TokenOnFailure policy) {
        resource.setTokenOnFailure(policy);
        return this;
    }

    /**
     * Sets the policy governing tokens waiting in the queue when this Part's
     * resource is repaired. Delegates to the underlying eBPMN {@link it.uniroma2.sel.ebpmn.resources.Resource}.
     *
     * <p>For composite Parts ({@link Subsystem}, {@link Redundant}), this policy
     * applies to the root resource registered in the {@link it.uniroma2.sel.syssl.behavior.Action}
     * and is the only one considered by the eBPMN engine. Policies set on child
     * {@link Performer}s inside a composite are ignored.
     *
     * <p>Default: {@link it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure#KEEP}.
     *
     * @param policy the queue-on-failure policy to apply
     * @return {@code this} for fluent chaining
     */
    public Part setQueueOnFailure(QueueOnFailure policy) {
        resource.setQueueOnFailure(policy);
        return this;
    }

    // -------------------------------------------------------------------------
    // Action factory methods
    // -------------------------------------------------------------------------

    /**
     * Creates an {@link Action} node allocated to this Part's resource.
     *
     * <p>The action will only execute when this Part's resource is available,
     * and will be suspended or restarted on failure according to the
     * {@link it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure} policy
     * configured on the underlying {@link it.uniroma2.sel.ebpmn.resources.Performer}.
     *
     * @param name           action name (matches the SysML v2 action usage name)
     * @param serviceTimeGen service time distribution sampled once per token arrival
     * @return the created {@link Action} node
     */
    public Action addAction(String name, RandomVariableGenerator serviceTimeGen) {
        Action action = new Action(name, system.getParticipant(), serviceTimeGen);
        action.addResource(resource);
        return action;
    }

    /**
     * Creates an {@link Action} node with a post-service {@link OnCompleted} hook.
     *
     * <p>The hook is invoked synchronously after the action completes service for
     * each token — after the resource is freed and the continuation token is
     * scheduled, but before the engine dequeues the next event.  This is the
     * correct window for updating a {@link WhileLoop} condition:
     *
     * <pre>
     *   WhileLoop loop = sensor.whileLoop("readLoop");
     *   Action read = sensor.addAction("readSensor", gen,
     *       (tokenId, time) -&gt; loop.setCondition(tokenId, sensorValue &gt; threshold));
     * </pre>
     *
     * @param name           action name
     * @param serviceTimeGen service time distribution
     * @param hook           callback invoked on service completion; must not be null
     * @return the created {@link Action} node
     */
    public Action addAction(String name, RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        Action action = new Action(name, system.getParticipant(), serviceTimeGen, hook);
        action.addResource(resource);
        return action;
    }

    // -------------------------------------------------------------------------
    // Message-flow factory methods — Part-to-Part (intra-system)
    // -------------------------------------------------------------------------

    /**
     * Creates an {@link AcceptAction} for intra-system message reception and
     * registers it under {@code messageLabel} in this Part's local registry.
     *
     * <p>Must be called <em>before</em> the corresponding
     * {@link #sendTo(String, Part, String, RandomVariableGenerator)} on the
     * sender Part.
     *
     * @param name           node name
     * @param source         the {@link RemoteSystem} that will send this message.
     *                       Currently not used for routing; retained for future extension
     *                       and to improve simulation code readability.
     * @param messageLabel   label used by the sender's {@code sendTo()} to resolve this node
     * @param serviceTimeGen service time distribution for the reception activity
     * @return the created {@link AcceptAction} node
     */
    public AcceptAction acceptFrom(String name, RemoteSystem source, String messageLabel,
                                   RandomVariableGenerator serviceTimeGen) {
        AcceptAction accept = new AcceptAction(name, system.getParticipant(), serviceTimeGen);
        accept.addResource(resource);
        acceptRegistry.put(messageLabel, accept);
        return accept;
    }

    /** Variant with post-service {@link OnCompleted} hook. */
    public AcceptAction acceptFrom(String name, RemoteSystem source, String messageLabel,
                                   RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        AcceptAction accept = new AcceptAction(name, system.getParticipant(), serviceTimeGen, hook);
        accept.addResource(resource);
        acceptRegistry.put(messageLabel, accept);
        return accept;
    }

    /**
     * Creates an {@link AcceptAction} for intra-system message reception and
     * registers it under {@code messageLabel} in this Part's local registry.
     *
     * <p>Must be called <em>before</em> the corresponding
     * {@link #sendTo(String, Part, String, RandomVariableGenerator)} on the
     * sender Part.
     *
     * @param name           node name
     * @param messageLabel   label used by the sender's {@code sendTo()} to resolve this node
     * @param serviceTimeGen service time distribution for the reception activity
     * @return the created {@link AcceptAction} node
     */
    public AcceptAction acceptFrom(String name, String messageLabel,
                                   RandomVariableGenerator serviceTimeGen) {
        AcceptAction accept = new AcceptAction(name, system.getParticipant(), serviceTimeGen);
        accept.addResource(resource);
        acceptRegistry.put(messageLabel, accept);
        return accept;
    }

    /** Variant with post-service {@link OnCompleted} hook. */
    public AcceptAction acceptFrom(String name, String messageLabel,
                                   RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        AcceptAction accept = new AcceptAction(name, system.getParticipant(), serviceTimeGen, hook);
        accept.addResource(resource);
        acceptRegistry.put(messageLabel, accept);
        return accept;
    }

    /**
     * Creates a {@link SendAction} targeting another Part's {@link AcceptAction}
     * within the same {@link SysMLSystem}.
     *
     * <p>The target Part must have already called
     * {@link #acceptFrom(String, String, RandomVariableGenerator)} with the same
     * {@code messageLabel}.
     *
     * @param name           node name
     * @param target         the Part that will receive the message
     * @param messageLabel   the message label registered on the target Part
     * @param serviceTimeGen service time distribution for the send activity
     * @return the created {@link SendAction} node
     * @throws IllegalStateException if no {@link AcceptAction} is registered under
     *                               {@code messageLabel} in the target Part
     */
    public SendAction sendTo(String name, Part target, String messageLabel,
                             RandomVariableGenerator serviceTimeGen) {
        AcceptAction targetAccept = target.getAcceptAction(messageLabel);
        if (targetAccept == null) {
            throw new IllegalStateException(
                    "No AcceptAction registered for label '" + messageLabel
                            + "' in Part '" + target.getName()
                            + "'. Call acceptFrom(name, label, gen) on the target Part first.");
        }
        SendAction send = new SendAction(name, system.getParticipant(), serviceTimeGen);
        send.addResource(resource);
        send.addMessageFlow(targetAccept, messageLabel);
        return send;
    }

    /** Variant with post-service {@link OnCompleted} hook. */
    public SendAction sendTo(String name, Part target, String messageLabel,
                             RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        AcceptAction targetAccept = target.getAcceptAction(messageLabel);
        if (targetAccept == null) {
            throw new IllegalStateException(
                    "No AcceptAction registered for label '" + messageLabel
                            + "' in Part '" + target.getName()
                            + "'. Call acceptFrom(name, label, gen) on the target Part first.");
        }
        SendAction send = new SendAction(name, system.getParticipant(), serviceTimeGen, hook);
        send.addResource(resource);
        send.addMessageFlow(targetAccept, messageLabel);
        return send;
    }

    // -------------------------------------------------------------------------
    // Message-flow factory methods — SysMLSystem-to-SysMLSystem (inter-system)
    // -------------------------------------------------------------------------

    /**
     * Creates an {@link AcceptAction} for inter-system message reception and
     * registers it under {@code messageLabel} in the owning
     * {@link SysMLSystem}'s message registry.
     *
     * <p>Must be called <em>before</em> the corresponding
     * {@link #sendTo(String, SysMLSystem, String, RandomVariableGenerator)} on
     * the sender side.
     *
     * @param name           node name
     * @param source         the {@link SysMLSystem} that will send this message.
     *                       Currently not used for routing; retained for future extension
     *                       and to improve simulation code readability.
     * @param messageLabel   the label used by the sender's {@code sendTo()} to resolve this node
     * @param serviceTimeGen service time distribution for the reception activity
     * @return the created {@link AcceptAction} node
     */
    public AcceptAction acceptFrom(String name, SysMLSystem source, String messageLabel,
                                   RandomVariableGenerator serviceTimeGen) {
        AcceptAction accept = new AcceptAction(name, system.getParticipant(), serviceTimeGen);
        accept.addResource(resource);
        system.registerAcceptAction(messageLabel, accept);
        return accept;
    }

    /** Variant with post-service {@link OnCompleted} hook. */
    public AcceptAction acceptFrom(String name, SysMLSystem source, String messageLabel,
                                   RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        AcceptAction accept = new AcceptAction(name, system.getParticipant(), serviceTimeGen, hook);
        accept.addResource(resource);
        system.registerAcceptAction(messageLabel, accept);
        return accept;
    }

    /**
     * Creates a {@link SendAction} targeting an {@link AcceptAction} registered
     * in {@code target}'s {@link SysMLSystem} message registry under
     * {@code messageLabel}.
     *
     * <p>The target system must have already called
     * {@link #acceptFrom(String, SysMLSystem, String, RandomVariableGenerator)}
     * with the same {@code messageLabel}.
     *
     * @param name           node name
     * @param target         the {@link SysMLSystem} that will receive the message
     * @param messageLabel   the label under which the target's AcceptAction is registered
     * @param serviceTimeGen service time distribution for the send activity
     * @return the created {@link SendAction} node
     * @throws IllegalStateException if no {@link AcceptAction} is registered under
     *                               {@code messageLabel} in the target system
     */
    public SendAction sendTo(String name, SysMLSystem target, String messageLabel,
                             RandomVariableGenerator serviceTimeGen) {
        AcceptAction targetAccept = target.getAcceptAction(messageLabel);
        if (targetAccept == null) {
            throw new IllegalStateException(
                    "No AcceptAction registered for label '" + messageLabel
                            + "' in SysMLSystem '" + target.getName()
                            + "'. Call acceptFrom(name, " + target.getName()
                            + ", \"" + messageLabel + "\", gen) on a Part in the target system first.");
        }
        SendAction send = new SendAction(name, system.getParticipant(), serviceTimeGen);
        send.addResource(resource);
        send.addMessageFlow(targetAccept, messageLabel);
        return send;
    }

    /** Variant with post-service {@link OnCompleted} hook. */
    public SendAction sendTo(String name, SysMLSystem target, String messageLabel,
                             RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        AcceptAction targetAccept = target.getAcceptAction(messageLabel);
        if (targetAccept == null) {
            throw new IllegalStateException(
                    "No AcceptAction registered for label '" + messageLabel
                            + "' in SysMLSystem '" + target.getName()
                            + "'. Call acceptFrom(name, " + target.getName()
                            + ", \"" + messageLabel + "\", gen) on a Part in the target system first.");
        }
        SendAction send = new SendAction(name, system.getParticipant(), serviceTimeGen, hook);
        send.addResource(resource);
        send.addMessageFlow(targetAccept, messageLabel);
        return send;
    }

    // -------------------------------------------------------------------------
    // Message-flow factory method — HLA distributed simulation
    // -------------------------------------------------------------------------

    /**
     * Creates a {@link SendAction} targeting a {@link RemoteNode} proxy in a
     * remote HLA federate.
     *
     * <p>The {@code remoteNode} is obtained via
     * {@link RemoteSystem#addRemoteNode(String)}, where the node name must
     * exactly match the name used by the remote federate's
     * {@link #acceptFrom(String, SysMLSystem, String, RandomVariableGenerator)}.
     *
     * <p>To switch from distributed to local simulation, replace the
     * {@link RemoteSystem} target with a local {@link SysMLSystem} target and
     * use {@link #sendTo(String, SysMLSystem, String, RandomVariableGenerator)}
     * — the rest of the model is identical.
     *
     * @param name           node name
     * @param remoteNode     proxy for the remote federate's accept node
     * @param messageLabel   the message label carried by the HLA interaction
     * @param serviceTimeGen service time distribution for the send activity
     * @return the created {@link SendAction} node
     */
    public SendAction sendTo(String name, RemoteNode remoteNode, String messageLabel,
                             RandomVariableGenerator serviceTimeGen) {
        SendAction send = new SendAction(name, system.getParticipant(), serviceTimeGen);
        send.addResource(resource);
        send.addMessageFlow(remoteNode, messageLabel);
        return send;
    }

    /** Variant with post-service {@link OnCompleted} hook. */
    public SendAction sendTo(String name, RemoteNode remoteNode, String messageLabel,
                             RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        SendAction send = new SendAction(name, system.getParticipant(), serviceTimeGen, hook);
        send.addResource(resource);
        send.addMessageFlow(remoteNode, messageLabel);
        return send;
    }

    // -------------------------------------------------------------------------
    // Control node factory methods
    // -------------------------------------------------------------------------

    /**
     * Creates a {@link Decide} control node (XOR split) in this Part's participant.
     *
     * @param name node name
     * @return the created {@link Decide} node
     */
    public Decide decide(String name) {
        return new Decide(name, system.getParticipant());
    }

    /**
     * Creates a {@link Merge} control node (XOR join) in this Part's participant.
     *
     * @param name node name
     * @return the created {@link Merge} node
     */
    public Merge merge(String name) {
        return new Merge(name, system.getParticipant());
    }

    /**
     * Creates a {@link Fork} control node (AND split) in this Part's participant.
     *
     * @param name node name
     * @return the created {@link Fork} node
     */
    public Fork fork(String name) {
        return new Fork(name, system.getParticipant());
    }

    /**
     * Creates a {@link Join} control node (AND join) in this Part's participant.
     *
     * @param name             node name
     * @param expectedBranches number of incoming branches to synchronise
     * @return the created {@link Join} node
     */
    public Join join(String name, int expectedBranches) {
        return new Join(name, system.getParticipant(), expectedBranches);
    }

    /**
     * Creates a {@link ForLoop} that repeats a body of actions exactly {@code n} times.
     *
     * @param name base name — internal nodes get suffixes "_entry" and "_exit"
     * @param n    number of iterations (must be ≥ 1)
     * @return the created {@link ForLoop}
     */
    public ForLoop forLoop(String name, int n) {
        return new ForLoop(name, system.getParticipant(), n);
    }

    /**
     * Creates a {@link WhileLoop} with do-while semantics (default condition = {@code true}).
     *
     * <p>The loop body always executes at least once.  The condition is updated by
     * calling {@link WhileLoop#setCondition(String, boolean)}, typically from an
     * {@link OnCompleted} hook on a body action:
     *
     * <pre>
     *   WhileLoop loop = sensor.whileLoop("readLoop");
     *   Action read = sensor.addAction("readSensor", gen,
     *       (tokenId, time) -&gt; loop.setCondition(tokenId, sensorValue &gt; threshold));
     * </pre>
     *
     * @param name base name — internal nodes get suffixes "_entry" and "_exit"
     * @return the created {@link WhileLoop}
     */
    public WhileLoop whileLoop(String name) {
        return new WhileLoop(name, system.getParticipant());
    }

    /**
     * Creates a {@link WhileLoop} with explicit default condition.
     *
     * @param name            base name — internal nodes get suffixes "_entry" and "_exit"
     * @param defaultContinue condition used before any hook fires;
     *                        {@code true} = do-while, {@code false} = while
     * @return the created {@link WhileLoop}
     */
    public WhileLoop whileLoop(String name, boolean defaultContinue) {
        return new WhileLoop(name, system.getParticipant(), defaultContinue);
    }

    // -------------------------------------------------------------------------
    // Internal accessor
    // -------------------------------------------------------------------------

    /**
     * Returns the {@link AcceptAction} registered under {@code messageLabel}
     * in this Part's local accept registry, or {@code null} if none exists.
     * Package-private: used by the intra-system
     * {@link #sendTo(String, Part, String, RandomVariableGenerator)} API.
     *
     * @param messageLabel the message label to look up
     * @return the registered {@link AcceptAction}, or {@code null}
     */
    AcceptAction getAcceptAction(String messageLabel) {
        return acceptRegistry.get(messageLabel);
    }
}