#!/bin/bash
# Runs N replications of the SkyWatch distributed simulation (GCS + drone).
# Usage (from the Sys-SL project root, with the RTI already running):
#   ./run_replications.sh <label> <replications> <base_seed>
#   e.g. ./run_replications.sh cold 100 1000
# The label only names the output folder (e.g. the alternative being simulated):
# rebuild the project in IntelliJ with the version of the federates to simulate.
# The other settings are taken from the federates' JSON configuration files.

LABEL=${1:?label required (e.g. cold or hot)}
N=${2:-100}
BASE_SEED=${3:-1000}

PROJECT=$(pwd)
JAVA=/Users/boccia/Library/Java/JavaVirtualMachines/openjdk-25/Contents/Home/bin/java
M2=/Users/boccia/.m2/repository
CP="$PROJECT/target/test-classes:$PROJECT/target/classes:\
$M2/it/uniroma2/sel/ebpmn/1.0-SNAPSHOT/ebpmn-1.0-SNAPSHOT.jar:\
$M2/com/fasterxml/jackson/core/jackson-databind/2.18.3/jackson-databind-2.18.3.jar:\
$M2/com/fasterxml/jackson/core/jackson-annotations/2.18.3/jackson-annotations-2.18.3.jar:\
$M2/com/fasterxml/jackson/core/jackson-core/2.18.3/jackson-core-2.18.3.jar:\
$M2/com/pitch/pRTI1516e/5.5.10/pRTI1516e-5.5.10.jar:\
$M2/com/pitch/pRTIcore/5.5.10/pRTIcore-5.5.10.jar:\
$M2/net/java/dev/jna/jna/5.12.1/jna-5.12.1.jar:\
$M2/net/java/dev/jna/jna-platform/5.12.1/jna-platform-5.12.1.jar:\
$M2/org/slf4j/slf4j-api/2.0.5/slf4j-api-2.0.5.jar:\
$M2/com/pitch/booster1516/5.5.10/booster1516-5.5.10.jar"

OUT=$PROJECT/src/test/output/skywatch/$LABEL
TIMEOUT=600   # max seconds per replication

for ((i = 1; i <= N; i++)); do
    RUN=$(printf "run_%03d" "$i")
    DIR=$OUT/$RUN
    mkdir -p "$DIR"

    # different seeds for drone and GCS; same seeds for every label
    SEED_DRONE=$(( (BASE_SEED + 2 * i) * 0x9E3779B97F4A7C15 ))
    SEED_GCS=$(( (BASE_SEED + 2 * i + 1) * 0x9E3779B97F4A7C15 ))

    # 1. GCS (controller) first
    "$JAVA" -cp "$CP" SkyWatch_GCS --seed "$SEED_GCS" --out "$DIR/gcs/" > "$DIR/gcs.log" 2>&1 &
    GCS_PID=$!

    # 2. wait until the GCS waits for the other federate, then start the drone
    t=0
    until grep -q "Waiting for the remaining" "$DIR/gcs.log"; do
        sleep 1; t=$((t + 1))
        if [ $t -ge 60 ]; then echo "$RUN: GCS not ready, aborting"; kill $GCS_PID; exit 1; fi
    done
    "$JAVA" -cp "$CP" SkyWatch_Drone --seed "$SEED_DRONE" --out "$DIR/drone/" > "$DIR/drone.log" 2>&1 &
    DRONE_PID=$!

    # 3. wait for both federates (with timeout)
    t=0
    while kill -0 $GCS_PID 2>/dev/null || kill -0 $DRONE_PID 2>/dev/null; do
        sleep 1; t=$((t + 1))
        if [ $t -ge $TIMEOUT ]; then
            echo "$RUN: timeout, killing federates"
            kill $GCS_PID $DRONE_PID 2>/dev/null
            break
        fi
    done
    wait $GCS_PID $DRONE_PID 2>/dev/null

    if grep -q "SIMULATION END" "$DIR/gcs.log" && grep -q "SIMULATION END" "$DIR/drone.log"; then
        echo "$RUN: ok (seeds $SEED_DRONE / $SEED_GCS)"
    else
        echo "$RUN: FAILED, see $DIR"
    fi
done
