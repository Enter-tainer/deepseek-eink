package moe.mgt.deepseekeink;

/**
 * Reserved seam for streaming-scroll paging.
 *
 * <p>DeepSeek 2.2.2's streaming auto-follow is measure-driven: the answer
 * (and thinking) item grows in height each token and Compose's measure grows
 * {@code firstVisibleItemOffset} monotonically, so the viewport creeps up on
 * every token. There is no LazyListState scroll call to intercept ({@code pq4}
 * scroll APIs are never invoked during streaming).
 *
 * <p>The primary remedy is {@link ThinkingCollapse}, which collapses the
 * thinking block by default so it no longer dominates the viewport. This class
 * currently installs no hooks; it remains as a seam if discrete half-screen
 * paging during the final-answer stream is needed later.
 */
final class StreamPager {
    private StreamPager() {
    }

    static void install(HookEntry module, ClassLoader classLoader) {
        module.info("stream pager seam registered (no active hook)");
    }
}
