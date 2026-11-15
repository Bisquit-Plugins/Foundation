package host.bisquit.foundation.devtour.client

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.platform.NativeImage
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.compat.jei.JeiTour
import host.bisquit.foundation.devtour.TourServer
import host.bisquit.foundation.map.client.CelestialMapScreen
import host.bisquit.foundation.player.client.GearClient
import host.bisquit.foundation.tool.client.GuideBookScreen
import host.bisquit.foundation.weather.client.AmbientLightning
import net.minecraft.client.CameraType
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.MouseHandler
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.ReceivingLevelScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.client.tutorial.TutorialSteps
import net.minecraft.commands.CommandSource
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ClickType
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.fml.ModList
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RenderFrameEvent
import net.neoforged.neoforge.common.ModConfigSpec
import net.neoforged.neoforge.common.NeoForge
import java.nio.file.Files
import java.nio.file.Path

/**
 * Plays a tour script in the client, one command per line ('#' starts a comment), at most one command per tick:
 *
 * - `wait <ticks>`, `settle [max ticks]` (until the chunks around the player are drawn), `arrive <dimension>` (until the
 *   player is in that dimension, at most a minute: the server may still be generating it after a teleport command), `log <text>`, `state`, `quit`
 * - `server <command>` runs a command on the integrated server as the player, with operator rights; failures go to the log.
 *   On a dedicated server the player sends it (op them first); the server's replies go to the log as `tour: chat:`
 * - `gear <slot>=<item>|empty ...`, `storm <kind> on|off`, `tame <type>`, `schematics`, `station <orbit>`: see [TourServer]
 * - `rejoin` leaves the dedicated server and joins it again; `respawn` respawns after death
 * - `camera first|back|front`, `look <yaw> <pitch>`, `hud on|off`, `guiscale <n>`, `render <chunks>`, `select <hotbar slot>`
 * - `aim sun|moon|<image index>` looks at the sun, opposite it or at a sky profile image, `time <ticks>` sets the day
 *   time and waits until the client has it, `daytime <fraction>` does so with that fraction
 *   of this body's day past noon (0 noon, .25 sunset, .5 midnight, .75 sunrise), `seek <target> [day|night]` sets the
 *   time when that target stands highest and looks at it, `fly` starts creative flight,
 *   `config <client option path> <value>` sets a boolean or integer client option (`client.moreStars false`),
 *   `bolt <degrees>` strikes a Venus background bolt in that direction (0 is +x, 90 is +z)
 * - `use [x y z [face]]` right clicks what the crosshair is on, or that block; `useentity <type>` the nearest such entity
 * - `press <key mapping>` clicks a key mapping (`key.use`, `key.foundation.celestial_map`), `hold <key mapping> <ticks>`
 * - `open gear|map|inventory|creative|guide|pause|title`, `close`
 * - `button <id>` presses a menu button of the open container (as `handleInventoryButtonClick`); `quick <item>`
 *   shift-clicks the first stack of that item in the player's inventory into the open container
 * - `click <x> <y> [button]`, `mouse <x> <y>`, `scroll <x> <y> <amount>` in GUI coordinates; `rclick` and `rmouse`
 *   take coordinates relative to the open container screen's top-left corner; `key <name>` (`e`, `escape`, `left`)
 *   and `type <text>` go to the open screen
 * - `jei <category>|list|each` opens a JEI recipe category of this mod, logs them, or screenshots every one
 * - `creative <tab id>|each` selects a creative tab in the open creative screen, or screenshots every page of this mod's tabs
 * - `shot <name> [x y width height]` saves the next frame, or a part of it in GUI coordinates, to `<out>/<name>.png`;
 *   `shot <name> gui [margin]` saves the open container screen's area
 * - `chat clear`
 */
internal object TourDriver {
    private lateinit var lines: MutableList<String>
    private lateinit var out: Path
    private var next = 0
    private var waiting = 0
    private var settling = 0
    private var arriving: ResourceLocation? = null
    private var arrivingTicks = 0
    private var timing: Long? = null
    private var timingTicks = 0
    private var pendingShot: Pair<String, List<Int>>? = null
    private val held = mutableMapOf<KeyMapping, Int>()
    private val log = Foundation.LOGGER

    fun start(script: Path, out: Path) {
        lines = Files.readAllLines(script).map { it.substringBefore('#').trim() }.filter(String::isNotEmpty).toMutableList()
        this.out = out
        Files.createDirectories(out)
        NeoForge.EVENT_BUS.addListener(::tick)
        NeoForge.EVENT_BUS.addListener(::frame)
        NeoForge.EVENT_BUS.addListener { event: ClientChatReceivedEvent.System ->
            if (Minecraft.getInstance().singleplayerServer == null) log.info("tour: chat: {}", event.message.string)
        }
        NeoForge.EVENT_BUS.addListener { event: ClientPlayerNetworkEvent.LoggingOut -> log.info("tour: logged out ({})",
            if (event.connection == null) "no connection" else "connection closed") }
    }

    private fun tick(event: ClientTickEvent.Pre) {
        val minecraft = Minecraft.getInstance()
        if (minecraft.player == null || minecraft.level == null) return
        held.entries.removeIf { entry ->
            entry.key.isDown = entry.value > 0
            entry.setValue(entry.value - 1)
            entry.value < 0
        }
        if (pendingShot != null) return
        if (waiting > 0) return run { waiting-- }
        arriving?.let { target ->
            if (minecraft.level?.dimension()?.location() != target && arrivingTicks++ < 1200) return
            if (arrivingTicks > 1200) log.warn("tour: never arrived in {}", target)
            arriving = null
        }
        timing?.let { target ->
            if (minecraft.level?.dayTime != target && timingTicks++ < 400) return
            if (timingTicks > 400) log.warn("tour: the client never reached day time {}", target)
            timing = null
        }
        if (settling > 0) {
            settling--
            if (minecraft.screen !is ReceivingLevelScreen && minecraft.levelRenderer.hasRenderedAllSections()) settling = 0
            return
        }
        if (next == 0) {
            minecraft.options.tutorialStep = TutorialSteps.NONE
            minecraft.tutorial.setStep(TutorialSteps.NONE)
            log.info("tour: started with {} commands", lines.size)
        }
        if (next >= lines.size) return
        val line = lines[next++]
        log.info("tour: {}", line)
        runCatching { run(minecraft, line) }.onFailure { log.error("tour: '{}' failed", line, it) }
        minecraft.toasts.clear()
    }

    private fun run(minecraft: Minecraft, line: String) {
        val command = line.substringBefore(' ')
        val rest = line.substringAfter(' ', "")
        val args = rest.split(' ').filter(String::isNotEmpty)
        val player = checkNotNull(minecraft.player)
        val screen = minecraft.screen
        when (command) {
            "wait" -> waiting = args[0].toInt() - 1
            "settle" -> settling = args.getOrNull(0)?.toInt() ?: 400
            "arrive" -> {
                arriving = ResourceLocation.parse(args[0])
                arrivingTicks = 0
            }
            "log" -> log.info("tour: {}", rest)
            "state" -> log.info("tour: in {} at {} yaw {} pitch {} holding {} screen {} hit {}", player.level().dimension().location(), player.position(),
                player.yRot, player.xRot, player.mainHandItem, screen?.javaClass?.simpleName, minecraft.hitResult?.location)
            "quit" -> minecraft.stop()
            "server" -> onServer(minecraft, rest) { server, serverPlayer ->
                server.commands.performPrefixedCommand(serverPlayer.createCommandSourceStack().withPermission(4).withSource(failures), rest)
            }
            in TourServer.commands -> onServer(minecraft, line) { _, serverPlayer -> TourServer.run(serverPlayer, line) }
            "rejoin" -> {
                val server = checkNotNull(minecraft.currentServer) { "not connected to a server" }
                minecraft.execute {
                    minecraft.level?.disconnect()
                    minecraft.disconnect()
                    ConnectScreen.startConnecting(TitleScreen(), minecraft, ServerAddress.parseString(server.ip), server, false, null)
                }
            }
            "respawn" -> {
                player.respawn()
                minecraft.setScreen(null)
            }
            "button" -> {
                val container = checkNotNull(screen as? AbstractContainerScreen<*>) { "no container screen open" }
                checkNotNull(minecraft.gameMode).handleInventoryButtonClick(container.menu.containerId, args[0].toInt())
            }
            "quick" -> {
                val container = checkNotNull(screen as? AbstractContainerScreen<*>) { "no container screen open" }
                val item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(args[0]))
                val slot = checkNotNull(container.menu.slots.find { it.container is Inventory && it.item.`is`(item) }) { "no ${args[0]} in the inventory" }
                checkNotNull(minecraft.gameMode).handleInventoryMouseClick(container.menu.containerId, slot.index, 0, ClickType.QUICK_MOVE, player)
            }
            "camera" -> minecraft.options.cameraType = when (args[0]) {
                "back" -> CameraType.THIRD_PERSON_BACK
                "front" -> CameraType.THIRD_PERSON_FRONT
                else -> CameraType.FIRST_PERSON
            }
            "look" -> {
                player.yRot = args[0].toFloat()
                player.xRot = args[1].toFloat()
                player.yRotO = player.yRot
                player.xRotO = player.xRot
                player.yHeadRot = player.yRot
                player.yBodyRot = player.yRot
            }
            "aim" -> {
                val (yaw, pitch) = SkyAim.look(checkNotNull(minecraft.level), player.getEyePosition(1f), args[0])
                insert(listOf("look $yaw $pitch"))
            }
            "time" -> setTime(args[0].toLong())
            "daytime" -> setTime(SkyAim.time(checkNotNull(minecraft.level), args[0].toDouble()))
            "seek" -> {
                val (from, to) = when (args.getOrNull(1)) { "night" -> .3 to .7; "day" -> -.2 to .2; else -> 0.0 to 1.0 }
                val time = SkyAim.seek(checkNotNull(minecraft.level), player.getEyePosition(1f), args[0], from, to)
                setTime(time)
                insert(listOf("aim ${args[0]}"))
            }
            "bolt" -> AmbientLightning.strike(Math.toRadians(args[0].toDouble()))
            "fly" -> {
                player.abilities.flying = true
                player.onUpdateAbilities()
                player.connection.send(ServerboundPlayerAbilitiesPacket(player.abilities))
            }
            "config" -> when (val option = AdminConfig.CLIENT_SPEC.values.get<ModConfigSpec.ConfigValue<*>>(args[0])) {
                is ModConfigSpec.BooleanValue -> option.set(args[1].toBooleanStrict())
                is ModConfigSpec.IntValue -> option.set(args[1].toInt())
                else -> error("no boolean or integer client option ${args[0]}")
            }
            "hud" -> minecraft.options.hideGui = args[0] == "off"
            "guiscale" -> {
                minecraft.options.guiScale().set(args[0].toInt())
                minecraft.resizeDisplay()
            }
            "render" -> minecraft.options.renderDistance().set(args[0].toInt())
            "select" -> player.inventory.selected = args[0].toInt()
            "use" -> if (args.isEmpty()) KeyMapping.click(minecraft.options.keyUse.key) else {
                val pos = BlockPos(args[0].toInt(), args[1].toInt(), args[2].toInt())
                val face = args.getOrNull(3)?.let { Direction.byName(it) } ?: Direction.UP
                val hit = BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false)
                checkNotNull(minecraft.gameMode).useItemOn(player, InteractionHand.MAIN_HAND, hit)
            }
            "useentity" -> {
                val type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(args[0]))
                val target = checkNotNull(
                    minecraft.level?.getEntities(player, player.boundingBox.inflate(8.0)) { it.type == type }?.minByOrNull { it.distanceToSqr(player) },
                ) { "no ${args[0]} nearby" }
                checkNotNull(minecraft.gameMode).interact(player, target, InteractionHand.MAIN_HAND)
            }
            "press" -> KeyMapping.click(mapping(minecraft, args[0]).key)
            "hold" -> held[mapping(minecraft, args[0])] = args[1].toInt()
            "open" -> when (args[0]) {
                "gear" -> GearClient.open()
                "map" -> minecraft.setScreen(CelestialMapScreen(null))
                "inventory" -> minecraft.setScreen(InventoryScreen(player))
                "creative" -> minecraft.setScreen(
                    CreativeModeInventoryScreen(player, player.connection.enabledFeatures(), minecraft.options.operatorItemsTab().get()),
                )
                "guide" -> minecraft.setScreen(GuideBookScreen())
                "pause" -> minecraft.setScreen(PauseScreen(true))
                "title" -> minecraft.setScreen(TitleScreen())
                else -> error("unknown screen ${args[0]}")
            }
            "close" -> screen?.onClose()
            "click", "rclick" -> {
                val (x, y) = position(command == "rclick", args)
                val button = args.getOrNull(2)?.toInt() ?: 0
                checkNotNull(screen).mouseClicked(x, y, button)
                screen.mouseReleased(x, y, button)
            }
            "mouse", "rmouse" -> {
                val (x, y) = position(command == "rmouse", args)
                val window = minecraft.window
                mouseX.setDouble(minecraft.mouseHandler, x * window.screenWidth / window.guiScaledWidth)
                mouseY.setDouble(minecraft.mouseHandler, y * window.screenHeight / window.guiScaledHeight)
            }
            "scroll" -> checkNotNull(screen).mouseScrolled(args[0].toDouble(), args[1].toDouble(), 0.0, args[2].toDouble())
            "key" -> {
                val key = InputConstants.getKey("key.keyboard.${args[0]}")
                if (screen != null) screen.keyPressed(key.value, 0, 0) else KeyMapping.click(key)
            }
            "type" -> rest.forEach { checkNotNull(screen).charTyped(it, 0) }
            "jei" -> {
                check(ModList.get().isLoaded("jei")) { "JEI is not loaded" }
                when (args[0]) {
                    "list" -> log.info("tour: JEI categories {}", JeiTour.categories())
                    "order" -> log.info("tour: JEI order {}", JeiTour.order())
                    "each" -> insert(JeiTour.categories().flatMap { listOf("jei $it", "wait 10", "mouse 0 0", "shot jei_${it.replace('/', '_')}",
                        "close", "wait 2") })
                    else -> check(JeiTour.show(args[0])) { "no JEI category ${args[0]}" }
                }
            }
            "shot" -> pendingShot = args[0] to if (args.getOrNull(1) == "gui") {
                val container = checkNotNull(screen as? AbstractContainerScreen<*>) { "no container screen open" }
                val margin = args.getOrNull(2)?.toInt() ?: 4
                listOf(container.guiLeft - margin, container.guiTop - margin, container.xSize + 2 * margin, container.ySize + 2 * margin)
            } else args.drop(1).map(String::toInt)
            "chat" -> minecraft.gui.chat.clearMessages(false)
            "creative" -> if (args[0] == "each") {
                insert(BuiltInRegistries.CREATIVE_MODE_TAB.entrySet().filter { it.key.location().namespace == Foundation.ID }.flatMap { (key, tab) ->
                    val pages = (tab.displayItems.size + 44) / 45
                    log.info("tour: tab {} items {}", key.location(), tab.displayItems.mapIndexed { i,
                        stack -> "$i=${BuiltInRegistries.ITEM.getKey(stack.item).path}" })
                    listOf("open creative", "wait 5", "creative ${key.location()}", "wait 5", "mouse 0 0") +
                        (0 until pages).flatMap { listOf("shot creative_${key.location().path}_$it", "scroll 0 0 -5", "wait 3") } + listOf("close", "wait 2")
                })
            } else {
                val tab = checkNotNull(BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.parse(args[0])))
                selectTab.invoke(checkNotNull(screen as? CreativeModeInventoryScreen) { "creative screen not open" }, tab)
            }
            else -> error("unknown tour command $command")
        }
    }

    private val failures = object : CommandSource {
        override fun sendSystemMessage(message: Component) = log.warn("tour: command failed: {}", message.string)
        override fun acceptsSuccess() = false
        override fun acceptsFailure() = true
        override fun shouldInformAdmins() = false
    }

    /**
     * Runs [action] on the integrated server, or on a dedicated server sends [command] as the player: `server` lines
     * as they are, [TourServer] lines as `/tour <line>` (the server needs `-Dfoundation.tourCommands=true`).
     */
    private fun onServer(minecraft: Minecraft, command: String, action: (MinecraftServer, ServerPlayer) -> Unit) {
        val player = checkNotNull(minecraft.player)
        val server = minecraft.singleplayerServer ?: return player.connection.sendCommand(
            if (command.substringBefore(' ') in TourServer.commands) "tour $command" else command.removePrefix("/"),
        )
        server.execute { action(server, checkNotNull(server.playerList.getPlayer(player.uuid))) }
    }

    private fun position(relative: Boolean, args: List<String>): Pair<Double, Double> {
        val container = Minecraft.getInstance().screen as? AbstractContainerScreen<*>
        val left = if (relative) checkNotNull(container) { "no container screen open" }.guiLeft else 0
        val top = if (relative) container?.guiTop ?: 0 else 0
        return args[0].toDouble() + left to args[1].toDouble() + top
    }

    /** Sets the day time and holds the script until the client has it. */
    private fun setTime(time: Long) {
        run(Minecraft.getInstance(), "server time set $time")
        timing = time
        timingTicks = 0
    }

    /** Plays [commands] next, before the rest of the script. */
    private fun insert(commands: List<String>) = lines.addAll(next, commands)

    private val selectTab = CreativeModeInventoryScreen::class.java.getDeclaredMethod("selectTab", CreativeModeTab::class.java).apply { isAccessible = true }

    private fun mapping(minecraft: Minecraft, name: String) = checkNotNull(minecraft.options.keyMappings.find { it.name == name }) { "no key mapping $name" }

    private val mouseX = MouseHandler::class.java.getDeclaredField("xpos").apply { isAccessible = true }
    private val mouseY = MouseHandler::class.java.getDeclaredField("ypos").apply { isAccessible = true }

    private fun frame(event: RenderFrameEvent.Post) {
        val (name, crop) = pendingShot ?: return
        pendingShot = null
        runCatching { save(name, crop) }.onFailure { log.error("tour: could not save {}", name, it) }
    }

    private fun save(name: String, crop: List<Int>) {
        val minecraft = Minecraft.getInstance()
        Screenshot.takeScreenshot(minecraft.mainRenderTarget).use { frame ->
            val file = out.resolve("$name.png")
            if (crop.size < 4) return frame.writeToFile(file)
            val scale = minecraft.window.guiScale
            val (x, y, width, height) = crop.map { (it * scale).toInt().coerceAtLeast(0) }
            val w = width.coerceAtMost(frame.width - x)
            val h = height.coerceAtMost(frame.height - y)
            NativeImage(w, h, false).use { part ->
                frame.copyRect(part, x, y, 0, 0, w, h, false, false)
                part.writeToFile(file)
            }
        }
        log.info("tour: saved {}", name)
    }
}
