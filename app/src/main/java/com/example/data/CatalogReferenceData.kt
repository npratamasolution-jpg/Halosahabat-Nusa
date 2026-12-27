package com.example.data

object CatalogReferenceData {

  /** Berbagai pilihan merek AC populer di dunia */
  val worldAcBrands = listOf(
    "Daikin",
    "Panasonic",
    "LG",
    "Samsung",
    "Sharp",
    "Mitsubishi Electric",
    "Mitsubishi Heavy Industries",
    "Gree",
    "Midea",
    "Toshiba",
    "Carrier",
    "York",
    "Trane",
    "Hitachi",
    "Fujitsu",
    "Haier",
    "Changhong",
    "Aux",
    "Hisense",
    "Polytron",
    "Aqua",
    "Electrolux",
    "TCL",
    "Sanyo",
    "Chigo",
    "Lennox",
    "Rheem",
    "Goodman",
    "Frigidaire",
    "Bosch",
  )

  /** Berbagai pilihan kapasitas AC dunia dalam satuan PK dan BTU */
  val worldAcCapacities = listOf(
    "0.5 PK (5.000 BTU/h)",
    "0.75 PK (7.000 BTU/h)",
    "1 PK (9.000 BTU/h)",
    "1.5 PK (12.000 BTU/h)",
    "2 PK (18.000 BTU/h)",
    "2.5 PK (24.000 BTU/h)",
    "3 PK (27.000 BTU/h)",
    "4 PK (36.000 BTU/h)",
    "5 PK (45.000 BTU/h)",
    "6 PK (54.000 BTU/h)",
    "8 PK (72.000 BTU/h)",
    "10 PK (90.000 - 100.000 BTU/h)",
    "12 PK (108.000 BTU/h)",
    "15 PK (135.000 BTU/h)",
    "20 PK (180.000 BTU/h)",
  )

  val cleaningServiceTypes = listOf(
    "Cuci AC Biasa",
    "Cuci AC Premium",
    "Cuci AC Overhaul",
  )

  val installAcConditions = listOf(
    "AC Baru",
    "AC Lama",
  )

  val acInverterTypes = listOf(
    "Inverter",
    "Non Inverter",
  )

  /** Pilihan pipa AC berdasarkan kapasitas 0.5 PK sampai dengan 10 PK */
  val acPipePkOptions = listOf(
    "0.5 PK",
    "0.75 PK",
    "1 PK",
    "1.5 PK",
    "2 PK",
    "2.5 PK",
    "3 PK",
    "4 PK",
    "5 PK",
    "6 PK",
    "8 PK",
    "10 PK",
  )

  val drainPipeTypes = listOf(
    "Selang Fleksibel",
    "Pipa PVC",
    "Selang Air Biasa",
  )

  val acScales = listOf(
    "Semua",
    "Residensial",
    "Komersial",
    "Industrial",
  )
}
