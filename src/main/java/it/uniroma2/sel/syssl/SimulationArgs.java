package it.uniroma2.sel.syssl;

import it.uniroma2.sel.ebpmn.configuration.SimulationConfig;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Loads the {@link SimulationConfig} of a simulation, applying the overrides
 * passed on the command line.
 *
 * <p>Each value is taken from the command line if present, otherwise from the
 * configuration file. All options are optional:
 * <ul>
 *   <li>{@code --config <file>}  configuration file (default: the path given by the caller);</li>
 *   <li>{@code --seed <n>}       seed of the random number generator;</li>
 *   <li>{@code --out <folder>}   output folder of logs and reports.</li>
 * </ul>
 * Without options, the configuration file is used as it is.
 *
 * <p>Typical use, in the {@code main} of a simulation:
 * <pre>
 *   SimulationConfig config = SimulationArgs.load(args, "src/test/resources/simulationConfig.json");
 * </pre>
 * e.g., to run a replication: {@code java ... MyFederate --seed 1014 --out /results/run_007/}
 *
 * @author Paolo Bocciarelli
 * @version 1.0-SNAPSHOT
 * @see SimulationConfig
 */
public final class SimulationArgs {

    private static final Set<String> OPTIONS = Set.of("config", "seed", "out");

    private SimulationArgs() {}   // utility class, not instantiable

    /**
     * Loads the configuration file and applies the command-line overrides.
     * The output folder is created if it does not exist.
     *
     * @param args              command-line arguments of the simulation
     * @param defaultConfigPath configuration file used when {@code --config} is not given
     * @return the simulation configuration
     * @throws IOException              if the configuration file cannot be read
     * @throws IllegalArgumentException if an option is unknown or has no value
     */
    public static SimulationConfig load(String[] args, String defaultConfigPath) throws IOException {
        Map<String, String> opts = parse(args);

        SimulationConfig config = SimulationConfig.load(opts.getOrDefault("config", defaultConfigPath));

        if (opts.containsKey("seed")) {
            config.setSeed(Long.parseLong(opts.get("seed")));
        }
        if (opts.containsKey("out")) {
            String out = opts.get("out");
            // file names are appended directly to the output folder
            config.setOutputFolder(out.endsWith(File.separator) ? out : out + File.separator);
        }

        new File(config.getOutputFolder()).mkdirs();
        return config;
    }

    /** Parses "--name value" pairs, e.g. "--seed 1014 --out /results/" -> {seed=1014, out=/results/}. */
    private static Map<String, String> parse(String[] args) {
        Map<String, String> opts = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            String name = args[i].startsWith("--") ? args[i].substring(2) : null;
            if (name == null || !OPTIONS.contains(name)) {
                throw new IllegalArgumentException("Unknown option: " + args[i]
                        + " (allowed: --config, --seed, --out)");
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for option: " + args[i]);
            }
            opts.put(name, args[i + 1]);
        }
        return opts;
    }
}