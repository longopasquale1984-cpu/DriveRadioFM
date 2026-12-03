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
        if (!reported || report.size() > 60) throw new AssertionError("Unhelpful or unbounded summary: " + report);
        if (DexInstructionWidths.width(0x71) != 3 || DexInstructionWidths.width(0x18) != 5) throw new AssertionError("Instruction widths");
        try { DexInstructionWidths.width(0xe3); throw new AssertionError("Reserved opcode accepted"); } catch (IllegalArgumentException expected) { }
        System.out.println("Static startup trace passed: actual call references, strings, payload skipping and bounded report");
    }
}
