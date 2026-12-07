package bg.hristomanov.education.sdd;

import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
public @interface TestCase {String id();String[] path();String[] useCases();}
