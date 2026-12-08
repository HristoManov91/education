package edu.legacy;

import graphql.language.*;
import graphql.parser.Parser;
import graphql.schema.GraphQLSchema;
import graphql.schema.idl.*;
import graphql.validation.Validator;
import java.util.*;

public final class DynamicPolicy {
    private final GraphQLSchema schema;
    private static final Map<String,Set<String>> allowed=Map.of("Query",Set.of("owners","owner"),"Owner",Set.of("id","name","zone"));
    public DynamicPolicy(String sdl){
        schema=new SchemaGenerator().makeExecutableSchema(new SchemaParser().parse(sdl),RuntimeWiring.newRuntimeWiring().build());
    }
    public Document admit(String source){
        if(source==null||source.isBlank()||source.length()>2048)throw new IllegalArgumentException("document size");
        final Document document;
        try{document=new Parser().parseDocument(source);}catch(RuntimeException e){throw new IllegalArgumentException("syntax",e);}
        if(document.getDefinitions().size()!=1||!(document.getDefinitions().getFirst() instanceof OperationDefinition op)
            ||op.getOperation()!=OperationDefinition.Operation.QUERY)throw new IllegalArgumentException("one query only");
        if(!op.getDirectives().isEmpty()||!op.getVariableDefinitions().isEmpty())throw new IllegalArgumentException("restricted literal-only policy");
        visit(op.getSelectionSet(),"Query",1,new int[]{0,0});
        if(!new Validator().validateDocument(schema,document,Locale.ROOT).isEmpty())throw new IllegalArgumentException("schema validation");
        return document;
    }
    private void visit(SelectionSet set,String parent,int depth,int[] counts){
        if(set==null||depth>3)throw new IllegalArgumentException("depth");
        for(var selection:set.getSelections()){
            if(!(selection instanceof Field field))throw new IllegalArgumentException("fragments are not supported");
            if(++counts[0]>8||field.getAlias()!=null&&++counts[1]>1)throw new IllegalArgumentException("structural budget");
            if(!allowed.getOrDefault(parent,Set.of()).contains(field.getName())||!field.getDirectives().isEmpty())throw new IllegalArgumentException("field");
            if(parent.equals("Query"))visit(field.getSelectionSet(),"Owner",depth+1,counts);
            else if(field.getSelectionSet()!=null)throw new IllegalArgumentException("scalar selection");
        }
    }
    // Deliberately simple lexical baseline, not BM25 or semantic retrieval.
    public record Entry(String coordinate,String description){}
    public static List<String> search(List<Entry> entries,String query,int k){
        if(k<1||k>10||query.length()>200)throw new IllegalArgumentException("search budget");
        Set<String> words=new HashSet<>(Arrays.asList(query.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")));
        return entries.stream().map(e->Map.entry(e,score(words,e.description())))
            .filter(x->x.getValue()>0)
            .sorted(Comparator.<Map.Entry<Entry,Integer>>comparingInt(Map.Entry::getValue).reversed().thenComparing(x->x.getKey().coordinate()))
            .limit(k).map(x->x.getKey().coordinate()).toList();
    }
    private static int score(Set<String> words,String description){
        Set<String> tokens=new HashSet<>(Arrays.asList(description.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")));
        tokens.retainAll(words);return tokens.size();
    }
}
