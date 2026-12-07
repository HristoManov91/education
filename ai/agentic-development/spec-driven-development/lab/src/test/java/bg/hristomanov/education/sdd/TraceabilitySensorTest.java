package bg.hristomanov.education.sdd;

import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class TraceabilitySensorTest {
    record Mapping(String kind,String className,String method,String id,String scenario,List<String> rules,List<String> path,List<String> useCases){}
    @Test void actualCompiledAnnotationsExportExactUseCaseAndJourneyMappings()throws Exception{
        Path root=Path.of("target","test-classes");var mappings=new ArrayList<Mapping>();
        try(var paths=Files.walk(root)){
            for(Path file:paths.filter(p->p.toString().endsWith(".class")&&!p.getFileName().toString().contains("$")).sorted().toList()){
                String name=root.relativize(file).toString().replace(java.io.File.separatorChar,'.').replaceFirst("\\.class$","");
                if(!name.startsWith("bg.hristomanov.education.sdd."))continue;
                Class<?> c=Class.forName(name,false,getClass().getClassLoader());
                String simple=c.getSimpleName();var tc=c.getAnnotation(TestCase.class);
                var methods=Arrays.stream(c.getDeclaredMethods()).filter(m->m.isAnnotationPresent(Test.class)).toList();
                if(simple.matches("TC\\d{3}.*IT")){assertNotNull(tc,name);assertEquals(1,methods.size(),name);}
                if(tc!=null){
                    assertTrue(simple.matches("TC"+tc.id().substring(3)+".*IT"),name);assertEquals(1,methods.size(),name);
                    mappings.add(new Mapping("TC",name,methods.getFirst().getName(),tc.id(),"",List.of(),List.of(tc.path()),List.of(tc.useCases())));
                }
                for(Method m:c.getDeclaredMethods()){
                    var uc=m.getAnnotation(UseCase.class);
                    if(simple.matches("UC\\d{3}.*IT")&&m.isAnnotationPresent(Test.class))assertNotNull(uc,name+"."+m.getName());
                    if(uc==null)continue;
                    assertTrue(m.isAnnotationPresent(Test.class));assertNull(tc);
                    assertTrue(simple.matches("UC"+uc.id().substring(3)+".*IT"),name);
                    mappings.add(new Mapping("UC",name,m.getName(),uc.id(),uc.scenario(),List.of(uc.businessRules()),List.of(),List.of()));
                }
            }
        }
        assertEquals(16,mappings.size()); // 14 UC methods + two journey methods; independent inventory also checked.
        JsonMapper.builder().build().writeValue(Path.of("target","test-mapping.json").toFile(),mappings);
        System.out.println("SDD_COMPILED_TRACE_MAPPINGS "+mappings.size());
    }
}
