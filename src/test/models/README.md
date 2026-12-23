# SkyWatch case study

This folder contains the SysML v2 model of the SkyWatch case study, a drone-based
surveillance system used to compare two design alternatives (DualAntenna and
DualCamera) against probabilistic requirements through HLA-based distributed simulation.

## Contents

- `SkyWatchCaseStudy.sysml`: SysML v2 model of the case study (requirements, system
  model, mission context with the two configurations, verification cases and
  simulation annotations).
- `SimulationMetadata.sysml`: Simulation Metadata Library imported by the model. The
  library is also maintained at https://github.com/uniroma2-sel/SimulationMetadata.

The Sys-SL federates are in `src/test/java`:

- `SkyWatch_GCS.java`: ground control station federate (federation controller);
- `SkyWatch_Drone_DualAntenna.java` and `SkyWatch_Drone_DualCamera.java`: drone
  federate for the two design alternatives, generated from the model by SysSLGen
  (https://github.com/uniroma2-sel/SysSLGen); the only manual revision is the number
  of iterations of the two `for` loops, marked in the code;
- `SkyWatch_Drone_DualAntenna_Manual.java` and `SkyWatch_Drone_DualCamera_Manual.java`:
  reference implementation of the drone federate, developed manually from the same
  model and used to validate the generated code.

The configuration files of the drone federates are in `src/test/resources`
(`simulationConfig_SkyWatch_DualAntenna.json` and
`simulationConfig_SkyWatch_DualCamera.json` for the generated federates,
`simulationConfig_SkyWatch.json` for the reference implementation).

## Running the experiments

The scripts `run_dualantenna.sh` and `run_dualcamera.sh`, in the project root, run the
replications of the two alternatives. They must be launched from the project root,
after building the project and with the RTI already running:

    ./run_dualantenna.sh [replications] [base_seed]
    ./run_dualcamera.sh  [replications] [base_seed]

The Java executable and the local Maven repository can be set through the environment
variables `JAVA` and `M2` (defaults: `java` and `$HOME/.m2/repository`).

The seeds of the two federates in each replication are derived from the base seed and
from the index of the replication. The two alternatives use the same seeds (common
random numbers). The results reported in the paper were obtained with 500 replications
per alternative.

## Raw results

The raw results of the experiments (500 replications per alternative) are available as
the asset `skywatch-raw-results.tar.gz` of the release `skywatch-v1.0`:
https://github.com/uniroma2-sel/Sys-SL/releases/tag/skywatch-v1.0

The archive contains one folder per replication (`dualantenna/run_XXXX/` and
`dualcamera/run_XXXX/`), each with:

- `drone/` and `gcs/`: output of the two federates; `run_report_tokens.csv` and
  `run_report_failures.csv` use `;` as field separator and `,` as decimal separator;
  `skyWatch.csv` and `gcs.csv` are the event logs of the executed actions;
- `drone.log` and `gcs.log`: console output of the two federates.
