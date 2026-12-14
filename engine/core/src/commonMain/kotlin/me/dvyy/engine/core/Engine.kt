package me.dvyy.engine.core

import io.ygdrasil.webgpu.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import me.dvyy.engine.Time
import me.dvyy.engine.core.coroutines.TriggeredCoroutineDispatcher
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.Size
import me.dvyy.engine.core.resources.TextureHandle
import me.dvyy.engine.core.resources.srgbVariant
import kotlin.coroutines.CoroutineContext
import kotlin.jvm.JvmInline

/**
 * Class responsible for initializing cross-platform wgpu resources and managing scenes.
 *
 * Individual platforms are responsible for maintaining [inputState] and passing events like [processEvents], [resizeWindow], [update].
 */
class Engine(
    private val wgpuContext: WGPUContext,
    val inputState: InputState,
) {
    val gpuResources = GPUResourceManager(wgpuContext.device)
    val pipelineCache = PipelineCache(wgpuContext.device, gpuResources)
    val graph = FrameGraph(wgpuContext, gpuResources, pipelineCache)
    var frame = 0
        private set
    private val scenes = mutableListOf<Scene>()


    init {
        val alphaMode = CompositeAlphaMode.Inherit.takeIf { wgpuContext.surface.supportedAlphaMode.contains(it) } ?: CompositeAlphaMode.Opaque
        configureSurface(alphaMode)
    }

    /**
     * Shaders output linear colors, which need an sRGB swapchain (view) to display correctly.
     *
     * - Desktop: wgpu usually offers an `-srgb` surface format first, so [srgbVariant] is a no-op.
     *   (wgpu4k's native surface ignores `viewFormats`, so a non-sRGB desktop surface would fail on the view.)
     * - Browser: canvases only accept `bgra8unorm`/`rgba8unorm`, but can allow an `-srgb` view via `viewFormats`,
     *   which [FrameGraph.compile] then creates.
     */
    private fun configureSurface(alphaMode: CompositeAlphaMode) {
        val format = wgpuContext.renderingContext.textureFormat
        val viewFormat = format.srgbVariant()
        wgpuContext.surface.configure(
            SurfaceConfiguration(
                device = wgpuContext.device,
                format = format,
                usage = setOf(GPUTextureUsage.RenderAttachment),
                viewFormats = if (viewFormat != format) setOf(viewFormat) else emptySet(),
                alphaMode = alphaMode
            )
        )
    }

    fun scene(builder: Scene.() -> Unit): SceneHandle {
        val scene = Scene(this, gpuResources, graph).apply(builder)
        scenes += scene
        return SceneHandle(scenes.lastIndex.toLong()) //TODO generations
    }

    var windowSize: Size.Fixed = Size.Fixed(0, 0) //TODO single source of truth for this is lower down
        private set

    fun resizeWindow(size: Size.Fixed) { // TODO not sure if this can be called off thread, maybe resize in update loop?
        if (size.width <= 0 || size.height <= 0) return // Ignore minimization
//        val wgpuContext = glfwContext.wgpuContext
        configureSurface(CompositeAlphaMode.Opaque)
        windowSize = size
        requestRedraw()
    }

    /** Frames left to render before going idle, see [requestRedraw]. */
    private var pendingFrames = 0

    /**
     * Whether [update] would render a frame. Platforms can use this to sleep until the next input event instead of
     * polling at the display rate.
     */
    val needsRedraw: Boolean
        get() = pendingFrames > 0 || AppDispatchers.hasPendingTasks()

    /**
     * Renders at least [frames] more frames before going idle. Input requests [INPUT_FRAMES], anything else that
     * changes what's on screen without input (async loads, animations) should call this.
     */
    fun requestRedraw(frames: Int = 1) {
        if (frames > pendingFrames) pendingFrames = frames
    }

    /** Number of [InputState.keyboardEvents] already sent to scenes, since they're kept until the end of the frame. */
    private var dispatchedKeyboardEvents = 0

    fun processEvents() {
        if (inputState.events.isNotEmpty() || inputState.keyboardEvents.size > dispatchedKeyboardEvents) requestRedraw(INPUT_FRAMES)
        inputState.events.forEach { event ->
            scenes.forEach { it.onInput[event]?.invoke(inputState) }
        }
        inputState.events.clear()
        val keyboardEvents = inputState.keyboardEvents
        keyboardEvents.forEachFrom(dispatchedKeyboardEvents) { event ->
            if (event.isKeyPress) scenes.forEach { it.onKeyPress?.invoke(inputState, event) }
        }
        dispatchedKeyboardEvents = keyboardEvents.size
    }

    /** Runs and renders one frame if [needsRedraw], otherwise does nothing. */
    fun update(currentTimeMillis: Long) {
        if (!needsRedraw) return
        if (pendingFrames > 0) pendingFrames--
        // Tasks (e.g. a finished asset load) may change what's drawn, render once more after running them
        if (AppDispatchers.hasPendingTasks()) requestRedraw()
        frame += 1
        Time.incrementFrameTime()
        val updateContext = FrameContext(windowSize, frame)
        AppDispatchers.Frontend.executeDispatchedTasks() //TODO launch async so this can run while backend runs
        scenes.forEach {
            it.onUpdate.forEach { it(updateContext) }
        }
        inputState.endFrame()
        dispatchedKeyboardEvents = 0
        AppDispatchers.Sync.executeDispatchedTasks()
        AppDispatchers.Backend.executeDispatchedTasks()
        with(RenderStage(wgpuContext.device)) {
            graph.setup()
            graph.compile()
            graph.execute()
        }
        wgpuContext.surface.present()
        graph.endFrame()
    }

    companion object {
        /**
         * Frames to render after an input event. The GUI hit-tests at the end of a frame and widgets read the result
         * the next one, whose changes (e.g. a button editing the construction) only reach the GPU buffers the frame
         * after that, since they're filled before the UI is declared.
         */
        const val INPUT_FRAMES = 3
    }
}

data class FrameContext(
    val windowSize: Size.Fixed,
    val frame: Int,
)

@DslMarker
annotation class RenderGraphDSL

/**
 * Stage when we prepare and call rendering operations, single thread, should be safe to read/write GPU resources, create new ones, send commands.
 */
@RenderGraphDSL
class RenderStage(val device: GPUDevice)

sealed interface LoadOp {
    val gpuLoadOp: GPULoadOp

    object Load : LoadOp {
        override val gpuLoadOp: GPULoadOp = GPULoadOp.Load
    }

    data class Clear(val clearValue: GPUColor) : LoadOp {
        override val gpuLoadOp: GPULoadOp = GPULoadOp.Clear
    }
}

data class RenderTarget(
    val texture: TransientTextureHandle,
    val loadOp: LoadOp,
)

//@RenderGraphDSL
class RenderPassBuilder {
    val usedMaterials = mutableListOf<MaterialInstance<*>>()
    var execute: context(RenderStage, FrameGraphExecuteContext) (cmd: GPURenderPassEncoder) -> Unit = {}
    val fragmentTargets = mutableListOf<RenderTarget>()
    var depthTarget: RenderTarget? = null

    fun uses(material: MaterialInstance<*>) {
        usedMaterials += material
    }

    fun uses(texture: TextureHandle) {}
    fun write(
        texture: TransientTextureHandle,
        loadOp: LoadOp = LoadOp.Clear(Color(0.0, 0.0, 0.0, 1.0)),
//        storeOp: GPUStoreOp = GPUStoreOp.Store,
    ) {
        fragmentTargets += RenderTarget(texture, loadOp)
    }

    fun writeDepth(
        texture: TransientTextureHandle,
        loadOp: LoadOp = LoadOp.Clear(Color(0.0, 0.0, 0.0, 1.0)),
//        storeOp: GPUStoreOp = GPUStoreOp.Store, //TODO add remaining parameters
    ) {
        depthTarget = RenderTarget(texture, loadOp)
    }

    fun execute(block: context(RenderStage, FrameGraphExecuteContext) (cmd: GPURenderPassEncoder) -> Unit) {
        execute = block
    }
}

@RenderGraphDSL
class InputContext {
    val map = mutableMapOf<InputEvent, InputState.() -> Unit>()
    var keyPress: (InputState.(KeyboardEvent) -> Unit)? = null
        private set

    /** Runs [block] for each key press (not typed text), see [KeyboardEvent]. */
    fun onKeyPress(block: InputState.(KeyboardEvent) -> Unit) {
        keyPress = block
    }

    fun onCursorMove(block: InputState.() -> Unit) {
        map[InputEvent.MOUSE_MOVE] = block
    }

    fun onCursorClick(block: InputState.() -> Unit) {
        map[InputEvent.MOUSE_BUTTON] = block
    }

    fun onScroll(block: InputState.() -> Unit) {
        map[InputEvent.SCROLL] = block
    }
}


@JvmInline
value class SceneHandle(val handle: Long)

@JvmInline
value class RenderPassHandle(val handle: Long)

object ApplicationScope : CoroutineScope {
    val job = Job()
    override val coroutineContext: CoroutineContext = job
}

object AppDispatchers {
    val Frontend = TriggeredCoroutineDispatcher("Frontend")
    val Sync = TriggeredCoroutineDispatcher("Sync")
    val Backend = TriggeredCoroutineDispatcher("Backend")

    fun hasPendingTasks() = Frontend.hasPendingTasks() || Sync.hasPendingTasks() || Backend.hasPendingTasks()
}