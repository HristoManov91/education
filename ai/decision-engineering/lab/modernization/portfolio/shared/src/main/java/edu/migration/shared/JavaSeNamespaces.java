package edu.migration.shared;
import javax.crypto.Cipher;
import javax.sql.DataSource;
import javax.xml.parsers.DocumentBuilderFactory;
public final class JavaSeNamespaces {
    public static String types(){return DataSource.class.getName()+"|"+Cipher.class.getName()+"|"+DocumentBuilderFactory.class.getName();}
}
