import org.pasttracks.ReadableHistory;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class HistoryReadabilityCheck {
    public static void main(String[] args) throws Exception {
        List<String> output=new ArrayList<>();int count=0,guides=0;
        for(String line:Files.readAllLines(Path.of(args[0]),StandardCharsets.UTF_8)) {
            String[] fields=line.split("\t",-1);for(int i=1;i<fields.length;i++)fields[i]=new String(Base64.getDecoder().decode(fields[i]),StandardCharsets.UTF_8);
            String summary=ReadableHistory.summary(fields[1],fields[2],fields[3],fields[4]);
            if(summary.isBlank()||!summary.endsWith(".")||summary.contains("…"))throw new AssertionError(fields[0]);
            if(summary.startsWith("Learn about "))guides++;
            if(count%347==0)output.add(fields[0]+" | "+summary);
            count++;
        }
        output.add(0,"Records checked: "+count+"; topic introductions used where no concise standalone fact was suitable: "+guides);
        Files.write(Path.of(args[1]),output,StandardCharsets.UTF_8);System.out.println(String.join("\n",output));
    }
}
