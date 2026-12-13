package br.com.pontopedagio.core;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;

/** Device-local reservations, not a record of payment. Atomic replacement; fail closed on corrupt storage. */
public final class AssociationLedger {
 private final Path path;
 public AssociationLedger(Path path){this.path=Objects.requireNonNull(path);}
 private static String norm(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).strip().replaceAll("\\s+"," ").toUpperCase(Locale.ROOT);}
 private static String hash(String... parts){
  try{var digest=MessageDigest.getInstance("SHA-256");for(String part:parts){byte[] bytes=part.getBytes(StandardCharsets.UTF_8);digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);}StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();}
  catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 }
 public static String appointment(String company,String assistance,LocalDate date){
  if(company.isBlank()||assistance.isBlank())throw new IllegalArgumentException("Atendimento incompleto");
  return hash(norm(company),norm(assistance),date.toString());
 }
 public static String fingerprint(Extractor.Transaction t){
  return hash(t.time().toString(),norm(t.plate()).replaceAll("[^A-Z0-9]",""),norm(t.description()),Long.toString(t.debitCents()));
 }
 private Map<String,String> read() throws IOException{
  var result=new HashMap<String,String>();if(Files.notExists(path))return result;
  for(String row:Files.readAllLines(path,StandardCharsets.UTF_8)){
   if(!row.matches("[0-9a-f]{64} [0-9a-f]{64}"))throw new IOException("Histórico de associação inválido");
   String[] p=row.split(" ");if(result.putIfAbsent(p[0],p[1])!=null)throw new IOException("Registro duplicado no histórico");
  }return result;
 }
 public Map<String,String> assignments(Extractor.Statement s)throws IOException{
  synchronized(AssociationLedger.class){var stored=read();var result=new HashMap<String,String>();for(var t:s.transactions()){String owner=stored.get(fingerprint(t));if(owner!=null)result.put(t.id(),owner);}return Map.copyOf(result);}
 }
 public void reserve(String owner,List<StatementReview.Candidate> selected)throws IOException{
  if(!owner.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Atendimento inválido");
  synchronized(AssociationLedger.class){
   var stored=read();var pending=new HashSet<String>();
   for(var c:selected){String key=fingerprint(c.transaction());if(!pending.add(key))throw new IllegalStateException("Possível duplicidade");String prior=stored.get(key);if(prior!=null&&!prior.equals(owner))throw new IllegalStateException("Passagem já reservada para outro atendimento");}
   // Never release old reservations silently: corrections require a dedicated reviewed reversal.
   for(String key:pending)stored.put(key,owner);
   Path parent=path.toAbsolutePath().getParent();Files.createDirectories(parent);Path tmp=Files.createTempFile(parent,"association-",".tmp");
   try{var rows=new ArrayList<String>();stored.forEach((k,v)->rows.add(k+" "+v));Collections.sort(rows);Files.write(tmp,rows,StandardCharsets.UTF_8);Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
  }
 }
}
