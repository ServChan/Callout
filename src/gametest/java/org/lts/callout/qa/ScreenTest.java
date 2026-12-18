package org.lts.callout.qa;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.narration.ScreenNarrationCollector;
import net.minecraft.network.chat.Component;
import org.lts.callout.CalloutConfig;
import org.lts.callout.CalloutHistory;
import org.lts.callout.gui.CalloutConfigScreen;
import org.lts.callout.gui.CalloutHistoryScreen;

public final class ScreenTest implements FabricClientGameTest {
    public void runTest(ClientGameTestContext ctx) {
        var origin = FabricLoader.getInstance().getModContainer("callout").orElseThrow().getOrigin().getPaths();
        check(origin.size() == 1 && origin.getFirst().toAbsolutePath().normalize().equals(java.nio.file.Path.of(System.getProperty("callout.qa.jar")).toAbsolutePath().normalize()), "Wrong JAR");
        var title = ctx.computeOnClient(c -> c.gui.screen());
        ctx.getInput().resizeWindow(1280, 720);
        ctx.runOnClient(c -> {
            c.options.guiScale().set(3); c.resizeGui();
            CalloutHistory.clear();
            CalloutHistory.setCurrentScope("Workshop");
            CalloutHistory.observeDisplayed(Component.literal("<Moss> Северный путь открыт."));
            String msg = "<Aster> Маяк готов, можно включать.";
            CalloutHistory.queuePing("Aster", msg, new CalloutConfig.Trigger("Маяк", "minecraft:block.note_block.pling", 0, 1));
            CalloutHistory.observeDisplayed(Component.literal(msg));
            CalloutHistory.observeDisplayed(Component.literal("<Moss> Вижу свет у ворот."));
            check(CalloutHistory.entries().size() == 1, "Silent mention not recorded");
            c.setScreenAndShow(new CalloutHistoryScreen());
        });
        ctx.waitTicks(4);
        check(ctx.computeOnClient(ScreenTest::inside), "History controls outside screen");
        ctx.getInput().setCursorPos(0, 0);
        ctx.takeScreenshot("callout-mention");
        ctx.getInput().resizeWindow(960, 720);
        ctx.waitTicks(4);
        check(ctx.computeOnClient(ScreenTest::inside), "History controls outside narrow screen");
        ctx.runOnClient(c -> c.setScreenAndShow(new CalloutConfigScreen(c.gui.screen())));
        int triggerCount = ctx.computeOnClient(c -> CalloutConfig.current().triggers.size());
        click(ctx, "callout.tab.triggers");
        checkNavigation(ctx, ">", "callout.triggers.next");
        click(ctx, "callout.button.add_trigger");
        checkNavigation(ctx, "<", "callout.triggers.previous");
        check(ctx.computeOnClient(ScreenTest::inside), "Trigger editor outside narrow screen");
        ctx.getInput().setCursorPos(0, 0);
        ctx.waitTicks(4);
        ctx.takeScreenshot("callout-trigger-compact");
        click(ctx, "callout.button.cancel");
        check(ctx.computeOnClient(c -> c.gui.screen() instanceof CalloutHistoryScreen), "Cancel did not return to parent");
        check(ctx.computeOnClient(c -> CalloutConfig.current().triggers.size()) == triggerCount, "Cancel changed saved triggers");
        ctx.runOnClient(c -> c.setScreenAndShow(new CalloutConfigScreen(c.gui.screen())));
        click(ctx, "callout.tab.triggers");
        ctx.runOnClient(c -> {
            for (var a : c.gui.screen().children()) {
                if (a instanceof net.minecraft.client.gui.components.EditBox field) { field.setValue("["); break; }
            }
        });
        click(ctx, "callout.match.text");
        check(ctx.computeOnClient(c -> c.gui.screen().children().stream().anyMatch(a -> a instanceof AbstractWidget w
                && w.getMessage().getString().equals(Component.translatable("callout.button.save").getString()) && !w.active)), "Malformed regex allowed save");
        click(ctx, "callout.button.cancel");
        ctx.runOnClient(c -> c.setScreenAndShow(title));
        ctx.waitTicks(4);
    }

    private static void checkNavigation(ClientGameTestContext ctx, String glyph, String key) {
        ctx.runOnClient(c -> {
            var screen = c.gui.screen();
            for (var child : screen.children()) if (child instanceof AbstractWidget widget
                    && widget.active && glyph.equals(widget.getMessage().getString())) {
                var collector = new ScreenNarrationCollector();
                collector.update(widget::updateNarration, NarrationTrigger.KEYBOARD);
                String name = Component.translatable(key).getString();
                check(!name.equals(key) && collector.collectNarrationText(true).contains(name),
                        "Trigger navigation does not announce " + key);
                return;
            }
            throw new AssertionError("Missing active glyph " + glyph);
        });
    }

    private static boolean inside(Minecraft c) {
        var s = c.gui.screen();
        if (s == null) return false;
        for (var a : s.children()) if (a instanceof AbstractWidget w && w.visible &&
                (w.getX() < 0 || w.getY() < 0 || (w.getX() + w.getWidth()) > s.width || (w.getY() + w.getHeight()) > s.height)) return false;
        return true;
    }

    private static void click(ClientGameTestContext ctx, String key) {
        var point = ctx.computeOnClient(c -> {
            var s = c.gui.screen();
            String label = Component.translatable(key).getString();
            for (var a : s.children()) if (a instanceof AbstractWidget w && w.active && label.equals(w.getMessage().getString()))
                return new double[] {(w.getX() + w.getWidth() * .5) * c.getWindow().getScreenWidth() / s.width,
                        (w.getY() + w.getHeight() * .5) * c.getWindow().getScreenHeight() / s.height};
            throw new AssertionError("Missing " + key);
        });
        ctx.getInput().setCursorPos(point[0], point[1]);
        ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(4);
    }

    private static void check(boolean valid, String problem) {
        if (!valid) throw new AssertionError(problem);
    }
}
