package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;

/** Calendar for the AGETRANSP Via Lagos weekday and holiday table. */
public final class StateTariffCalendar {
 private StateTariffCalendar(){}
 private static LocalDate easter(int y){
  int a=y%19,b=y/100,c=y%100,d=b/4,e=b%4,f=(b+8)/25,g=(b-f+1)/3;
  int h=(19*a+b-d-g+15)%30,i=c/4,k=c%4,l=(32+2*e+2*i-h-k)%7,m=(a+11*h+22*l)/451;
  int month=(h+l-7*m+114)/31,day=(h+l-7*m+114)%31+1;
  return LocalDate.of(y,month,day);
 }
 /** Municipal holidays whose application to this toll has not been established remain pending. */
 public static BigDecimal price(LocalDate date,BigDecimal weekday,BigDecimal holiday){
  if(date==null||date.getYear()<2020||date.getYear()>2100)return null;
  var dow=date.getDayOfWeek();
  if(dow==DayOfWeek.SATURDAY||dow==DayOfWeek.SUNDAY)return holiday;
  var md=MonthDay.from(date);
  if(md.equals(MonthDay.of(12,8)))return null;
  for(var fixed:new int[][]{{1,1},{4,21},{4,23},{5,1},{9,7},{10,12},{11,2},{11,15},{11,20},{12,25}})
   if(md.equals(MonthDay.of(fixed[0],fixed[1])))return holiday;
  var pascoa=easter(date.getYear());
  if(date.equals(pascoa.minusDays(2))||date.equals(pascoa.minusDays(47)))return holiday;
  return weekday;
 }
}
