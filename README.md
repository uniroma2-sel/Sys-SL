# Sys-SL (System Simulation Language)

A simulation framework for SysML v2 models, developed at the Systems Engineering Lab, Università di Roma Tor Vergata. Sys-SL maps SysML v2 structural and behavioral constructs to a discrete-event simulation model executed by the eBPMNv2 engine.

**Authors:** Paolo Bocciarelli

---

## Prerequisites

- Java 21 or later
- Apache Maven 3.8 or later
- Pitch pRTI Student Edition 5.5.10
- eBPMNv2 (see Step 2)

---

## Step 1 — Obtain and register Pitch pRTI Student Edition

The Pitch pRTI jars are required for compilation. They are **not included** in this repository and **cannot be redistributed**: each user must register individually to obtain their own copy.

Register and download Pitch pRTI Student Edition 5.5.10 at:
https://pitchtechnologies.com/prti/

Pitch pRTI does not need to be installed — simply extract the downloaded archive to any directory on your machine. Then register the three jars in your local Maven repository by running the following commands from a terminal, replacing `/path/to/prti/lib/` with the actual path to the extracted Pitch lib directory:

```bash
mvn install:install-file \
    -Dfile=/path/to/prti/lib/pRTI1516e.jar \
    -DgroupId=com.pitch \
    -DartifactId=pRTI1516e \
    -Dversion=5.5.10 \
    -Dpackaging=jar

mvn install:install-file \
    -Dfile=/path/to/prti/lib/pRTIcore.jar \
    -DgroupId=com.pitch \
    -DartifactId=pRTIcore \
    -Dversion=5.5.10 \
    -Dpackaging=jar

mvn install:install-file \
    -Dfile=/path/to/prti/lib/booster1516.jar \
    -DgroupId=com.pitch \
    -DartifactId=booster1516 \
    -Dversion=5.5.10 \
    -Dpackaging=jar
```

You only need to do this once per machine.

---

## Step 2 — Clone and install eBPMNv2

Sys-SL depends on eBPMNv2, which must be installed in your local Maven repository before building Sys-SL. Full installation instructions are available in the eBPMNv2 README at:
https://github.com/uniroma2-sel/eBPMN

```bash
git clone https://github.com/uniroma2-sel/eBPMN.git
cd eBPMN
mvn install
```

---

## Step 3 — Clone and build Sys-SL

```bash
git clone https://github.com/uniroma2-sel/Sys-SL.git
cd Sys-SL
mvn install
```

---

## Repository

https://github.com/uniroma2-sel/Sys-SL
