package bg.hristomanov.education.sdd;

import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
public @interface UseCase {String id();String scenario();String[] businessRules();}
