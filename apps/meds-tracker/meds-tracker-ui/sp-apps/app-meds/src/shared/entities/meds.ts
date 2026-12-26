/** Days are texts such as '2027-02-01', and amounts are in the unit of the medicine. */
export type Day = string ;

export type Form = 'TABLET' | 'CAPSULE' | 'SYRUP' | 'SPRAY' ;
export type PackType = 'STRIP' | 'BOTTLE' | 'UNIT' ;
export type StrengthUnit = 'MCG' | 'MG' | 'G' | 'IU' | 'PERCENT' ;
export type DayPattern = 'DAILY' | 'WEEKDAYS' | 'INTERVAL' | 'MONTHLY' ;
export type EntryKind = 'COUNT' | 'RECEIVED' | 'RETURNED' | 'DISCARDED' | 'CORRECTION' ;
export type OrderKind = 'MONTHLY' | 'EARLY' ;
export type OrderState = 'PLACED' | 'RECEIVED' | 'CANCELLED' ;

export interface Medicine {
  id:number ;
  name:string ;
  form:Form ;
  packType:PackType ;
  packSize:number ;
  // Of one pack, in rupees. Null if it isn't known
  packPrice:number | null ;
  left:number ;
  onTheWay:number ;
  // Null if that is far away, or nobody takes it. With what is on its way
  runsOut:Day | null ;
  // The same, but only with what is really there
  stockRunsOut:Day | null ;
  // Null if nothing is on its way
  nextArrival:Day | null ;
  // As runsOut, but for the time after the next delivery. Null if there is none
  runsOutAfterArrival:Day | null ;
  inUse:boolean ;
  // Whether anybody has said yet how much there is
  counted:boolean ;
  lastCounted:Day | null ;
  lastReceived:Day | null ;
}

export interface MedicineInput {
  name:string ;
  form:Form ;
  packType:PackType ;
  packSize:number ;
  // Of one pack, in rupees. Null if it isn't known
  packPrice:number | null ;
  notes:string | null ;
}

export interface StockEntry {
  id:number ;
  day:Day ;
  kind:EntryKind ;
  amount:number ;
  note:string | null ;
  fromOrder:boolean ;
}

export interface Strength {
  // Null, like its unit, if it isn't known
  strength:number | null ;
  strengthUnit:StrengthUnit | null ;
  // In the unit of the medicine. Null without a strength, or if that is in percent
  perAmount:number | null ;
}

/** One chemical in a medicine. */
export interface Ingredient extends Strength {
  chemicalId:number ;
  name:string ;
  // What it does
  action:string | null ;
  // How it acts
  mechanism:string | null ;
}

/** A medicine that contains a chemical, and how much of it. */
export interface ChemicalUse extends Strength {
  medicine:Medicine ;
}

export interface Chemical {
  id:number ;
  name:string ;
  // What it does
  action:string | null ;
  // How it acts
  mechanism:string | null ;
  uses:ChemicalUse[] ;
}

export interface MedicineDetail {
  medicine:Medicine ;
  // Empty if it isn't known
  composition:Ingredient[] ;
  notes:string | null ;
  formFixed:boolean ;
  regimens:Regimen[] ;
  entries:StockEntry[] ;
}

export interface RegimenInput {
  medicineId:number ;
  morning:number ;
  afternoon:number ;
  evening:number ;
  night:number ;
  dayPattern:DayPattern ;
  weekdays:string[] ;
  intervalDays:number | null ;
  // From 1 to 31. Only for MONTHLY
  monthDay:number | null ;
  startDate:Day ;
  endDate:Day | null ;
  note:string | null ;
}

export interface Regimen extends RegimenInput {
  id:number ;
  personId:number ;
  personName:string ;
  medicineName:string ;
  form:Form ;
  // It lasts today, or begins later
  current:boolean ;
}

export interface Person {
  id:number ;
  name:string ;
  regimens:Regimen[] ;
}

export interface PlanLine {
  medicineId:number ;
  name:string ;
  form:Form ;
  packType:PackType ;
  packSize:number ;
  // Of one pack, in rupees. Null if it isn't known
  packPrice:number | null ;
  left:number ;
  onTheWay:number ;
  needed:number ;
  suggested:number ;
  packs:number ;
  runsOut:Day | null ;
  buyBy:Day | null ;
  lastsUntil:Day | null ;
  counted:boolean ;
}

/** What to buy, before it is ordered. */
export interface Plan {
  kind:OrderKind ;
  orderDate:Day ;
  buyOn:Day ;
  arrivesOn:Day ;
  // When the following order arrives
  mustLastUntil:Day ;
  coversUntil:Day ;
  // Of the whole order. 0 if there is none
  discountPercent:number ;
  lines:PlanLine[] ;
}

export interface OrderItem {
  medicineId:number ;
  name:string ;
  form:Form ;
  packType:PackType ;
  packSize:number ;
  // Of one pack, in rupees. Null if it isn't known
  packPrice:number | null ;
  ordered:number ;
  received:number | null ;
}

export interface Order {
  id:number ;
  kind:OrderKind ;
  state:OrderState ;
  orderDate:Day ;
  placedOn:Day ;
  expectedOn:Day ;
  closedOn:Day | null ;
  coversUntil:Day ;
  // Of the whole order. 0 if there is none
  discountPercent:number ;
  items:OrderItem[] ;
}

/** What is taken in 30 days, with the doses of today. */
export interface MonthlyNeed {
  medicineId:number ;
  name:string ;
  form:Form ;
  packType:PackType ;
  packSize:number ;
  // Of one pack, in rupees. Null if it isn't known
  packPrice:number | null ;
  amount:number ;
  takenBy:string[] ;
}

export interface Schedule {
  orderDay:number ;
  deliveryDays:number ;
  marginDays:number ;
  noticeDays:number ;
}

export interface Overview {
  today:Day ;
  people:number ;
  regimens:number ;
  noticeOn:Day ;
  next:Plan ;
  early:Plan ;
  waiting:Order[] ;
  medicines:Medicine[] ;
  // Names of people, by medicine
  takenBy:Record<string, string[]> ;
}
