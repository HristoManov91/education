package bg.hristomanov.education.sdd;

import javax.sql.DataSource;
import org.jooq.*;
import org.jooq.impl.DSL;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import bg.hristomanov.education.sdd.adapter.JooqReservations;
import bg.hristomanov.education.sdd.application.Reservations;
import bg.hristomanov.education.sdd.api.ReservationApi;
@SpringBootConfiguration
@EnableAutoConfiguration
public class BookingApp {
    public static void main(String[] args){SpringApplication.run(BookingApp.class,args);}
    @Bean DSLContext dsl(DataSource ds){return DSL.using(new TransactionAwareDataSourceProxy(ds),SQLDialect.POSTGRES);}
    @Bean DataSourceTransactionManager transactionManager(DataSource ds){return new DataSourceTransactionManager(ds);}
    @Bean Reservations reservations(DSLContext db,DataSourceTransactionManager manager){
        var tx=new TransactionTemplate(manager);tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return new Reservations(new JooqReservations(db,tx));
    }
    @Bean ReservationApi reservationApi(Reservations service){return new ReservationApi(service);}
}
