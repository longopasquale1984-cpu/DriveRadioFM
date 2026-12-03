package it.driveradio.fm;
import java.nio.file.*;
import java.util.*;
public final class StartupTraceTest {
    public static void main(String[] args) throws Exception {
        DexInspector info = new DexInspector(true);
        info.read(Files.readAllBytes(Paths.get(args[0])));
        boolean edge = false, literal = false;
        for (Map.Entry<String,List<String>> method : info.calls.entrySet()) {
            for (String ref : method.getValue()) {
                if (method.getKey().contains("#prepareAudio(") && ref.contains("FakeAudio;#requestSource(")) edge = true;
                if (ref.contains("#unused(")) throw new AssertionError("Payload or declaration misread as a call");
            }
        }
        for (List<String> values : info.literals.values()) if (values.contains("fm_radio_on")) literal = true;
        if (!edge || !literal || !info.traceErrors.isEmpty()) throw new AssertionError("Code trace incomplete: " + info.traceErrors);
        if (!"7".equals(info.startupConstants.get("Lcom/jancar/sdk/audio/FakeAudio;#SOURCE_RADIO"))) throw new AssertionError("Static source constant missing");
        List<String> report = StartupReport.summarize(info);
        boolean reported = false;
        for (String line : report) if (line.contains("prepareAudio") && line.contains("requestSource")) reported = true;
        if (!reported || report.size() > 70) throw new AssertionError("Unhelpful or unbounded summary: " + report);
        if (DexInstructionWidths.width(0x71) != 3 || DexInstructionWidths.width(0x18) != 5) throw new AssertionError("Instruction widths");
        try { DexInstructionWidths.width(0xe3); throw new AssertionError("Reserved opcode accepted"); } catch (IllegalArgumentException expected) { }
        if (StartupProfile.includes("Lcom/jancar/radio/R$id;", null)) throw new AssertionError("Resource class included");
        if (!StartupProfile.includes("Lcom/jancar/custom/Launcher;", "Lcom/jancar/custom/Launcher;")) throw new AssertionError("Actual launcher excluded");
        if (StartupProfile.meaningfulConstant("Lcom/jancar/radio/data/FinalRadioCtrl;", "Radio_1")) throw new AssertionError("UI constant included");
        info.calls.put("Lcom/jancar/radio/FmService;#asyncAudio()V", Arrays.asList("Landroid/media/AudioTrack;#play()V"));
        info.calls.put("Lcom/jancar/radio/FmService;#ui()V", Arrays.asList("Landroid/content/Context;#getResources()Landroid/content/res/Resources;"));
        String focused = StartupReport.summarize(info).toString();
        if (!focused.contains("AudioTrack.play") || focused.contains("getResources")) throw new AssertionError("Audio prioritization or Resources false positive");
        String route = AudioRouteReport.full(info).toString();
        if (!route.contains("requestSource(I,String)") || !route.contains("INVOKE {v") || !route.contains("CONST v") || !route.contains(" = 7"))
            throw new AssertionError("Invocation prototype, registers or constant lost: " + route);
        if (!route.contains("FIELD op=60") || !route.contains("FakeAudio;#source")) throw new AssertionError("Dynamic field lost: " + route);
        if (AudioRouteReport.routeCall("Lcom/jancar/services/audio/AudioCtrl;#test()V", "Lcom/jancar/services/audio/AudioCtrl;#requestRadioTa()V"))
            throw new AssertionError("Traffic announcement mistaken for FM source");
        if (AudioRouteReport.summarize(info).size() > 80) throw new AssertionError("Route report unbounded");
        System.out.println("Static startup trace passed: actual call references, strings, payload skipping and bounded report");
    }
}
