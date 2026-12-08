package edu.migration.claims;
import edu.migration.shared.Claim;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
@SpringBootApplication
@EntityScan(basePackageClasses=Claim.class)
public class ClaimsApplication {
    public static void main(String[] args){SpringApplication.run(ClaimsApplication.class,args);}
}
