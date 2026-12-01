library package SimulationMetadata {
    doc /*
     * Simulation Metadata Library: SysML v2 metadata for the simulation-based
     * V&V of systems with Sys-SL (simulation configuration, simulated systems,
     * HLA federates, performance and reliability parameters, redundancy).
     * https://github.com/uniroma2-sel/SimulationMetadata
     */

    private import ScalarValues::*;

    enum def SimulationModeKind {
        LOCAL;
        DISTRIBUTED;
    }
    enum def TimeUnitKind {
        nanoseconds;
        microseconds;
        milliseconds;
        seconds;
        minutes;
        hours;
        days;
    }
    enum def StandbyKind {
        HOT;
        COLD;
    }
    enum def TokenPolicy {
        DELAY;
        DISCARD;
        RESTART;
    }
    enum def QueuePolicy {
        KEEP;
        FLUSH;
    }

    metadata def SimulationConfig {
        attribute mode          : SimulationModeKind;
        attribute federationName : String[0..1];   // only for DISTRIBUTED
        attribute simEngine     : String[0..1];   // documentation only
        attribute replications  : Integer;
        attribute duration      : Real;
        attribute timeUnit      : TimeUnitKind;
        attribute precision     : Integer;
        attribute seed          : Integer[0..1];   // base seed of the replications; none: random
        attribute rtiHostName   : String[0..1];   // only for DISTRIBUTED
        attribute rtiPortNumber : Integer[0..1];  // only for DISTRIBUTED
        attribute outputFolder  : String;
    }
    metadata def SimulatedSystem {
        doc /* Identifies a part of the subject of the case annotated with
             * SimulationConfig, or a variant of one of its variation parts,
             * that is mapped onto a system of the simulation model, and
             * specifies how its tokens are generated. */
        attribute numberOfTokens     : Integer;
        attribute interarrivalPDF    : String[0..1];   // not needed with a single token
        attribute interarrivalParams : String[0..1];   // comma-separated name=value pairs
    }
    metadata def Federate :> SimulatedSystem {
        doc /* A simulated system that is executed as an HLA federate in a
             * distributed simulation. It inherits the attributes of
             * SimulatedSystem and adds the HLA-specific ones. */
        attribute federateName : String;
        attribute lookahead    : Real;
        attribute isController : Boolean;
        attribute generateCode : Boolean;
    }
    metadata def ActionPerformanceConfig {
        attribute serviceTimePDF    : String;
        attribute serviceTimeParams : String;
    }
    metadata def PartReliabilityConfig {
        attribute mttfPDF        : String[0..1];
        attribute mttfParams     : String[0..1];
        attribute mttrPDF        : String[0..1];   // no MTTR: the part is never repaired
        attribute mttrParams     : String[0..1];
        attribute tokenOnFailure : TokenPolicy[0..1];
        attribute queueOnFailure : QueuePolicy[0..1];
        attribute switchTimePDF    : String[0..1];   // only for parts with RedundantComponent; none: instantaneous switch
        attribute switchTimeParams : String[0..1];
    }
    metadata def RedundantComponent {
        doc /* Structural annotation: redundancy is a property of the
             * architecture, hence it is applied in the system model. */
        attribute standbyMode : StandbyKind;
    }
}
