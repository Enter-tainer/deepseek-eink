package moe.mgt.deepseekeink;

/**
 * Collapses DeepSeek's chain-of-thought ("thinking") block by default.
 *
 * <p>The expand/collapse state is a per-fragment Boolean stored in
 * {@code uo.e} (a Compose SnapshotStateMap, obfuscated {@code wo7}), keyed by
 * the thinking-fragment id. Semantics are inverted: {@code false} = expanded,
 * {@code true} = collapsed. The state is read through {@code h00.f}, which
 * returns {@code uo.e.get(id)} or {@code false} (expanded) when the key is
 * absent, and the streaming path seeds {@code Boolean.FALSE} for every thinking
 * fragment. Forcing {@code h00.f} to return {@code true} makes the thinking
 * block render collapsed everywhere, regardless of the default or the seed.
 */
final class ThinkingCollapse {
    private ThinkingCollapse() {
    }

    static void install(HookEntry module, ClassLoader classLoader) {
        try {
            Class<?> stateGetter = Class.forName("h00", false, classLoader);
            module.hookAllMethods(stateGetter, "f", chain -> {
                Object result = chain.proceed();
                if (result instanceof Boolean && !(Boolean) result) {
                    return Boolean.TRUE;
                }
                return result;
            });
            module.info("thinking-collapse installed");
        } catch (Throwable throwable) {
            module.error("failed to install thinking-collapse", throwable);
        }
    }
}
