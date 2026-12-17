**FREE
// =================================================================
// PROGRAMA : RETCES01
// DESCRIP  : SIMULACION RETIRO PARCIAL DE CESANTIAS
// AUTOR    : JPM    14/03/2011
// -----------------------------------------------------------------
// MODIF    : LAG    12/09/2014  SE AGREGA TOPE POR MATRICULA (ED)
// MODIF    : CRV    03/02/2016  CORRIGE CAIDA MCH1210 EN CALCULO NETO
// MODIF    : JPM    20/11/2017  CALAMIDAD DOMESTICA (PEND. JURIDICA)
// MODIF    : DMO    15/01/2023  ACTUALIZA TABLA FESTIVOS
// -----------------------------------------------------------------
// ENTRADA  : ID DE SOLICITUD (RETCESPF)
// SALIDA   : RSCODRES / RSMONAPR / RSFECVAL EN RETCESPF
//            A00 APROBADO TOTAL     A01 APROBADO PARCIAL
//            R01 MOTIVO NO VALIDO   R02 NO CUMPLE ANTIGUEDAD
//            R03 SIN SALDO          R04 MONTO INVALIDO
//            R99 SOLICITUD NO EXISTE
// =================================================================
ctl-opt dftactgrp(*no) actgrp(*caller) datfmt(*iso) option(*srcstmt);

dcl-f RETCESPF usage(*update) keyed;

dcl-pi RETCES01;
  pIdSol   char(10);
  pCodRes  char(3);
end-pi;

// ---------------------------------------------------------------
// CONSTANTES
// ---------------------------------------------------------------
dcl-c PCT_MAX     0.90;        // PORCENTAJE MAXIMO DE RETIRO
dcl-c MESES_VIV   12;          // ANTIGUEDAD MINIMA VIVIENDA
dcl-c DIA_CORTE   25;          // DIA DE CORTE PARA VALORACION
dcl-c DOMINGO_REF d'2000-01-02';

// ---------------------------------------------------------------
// VARIABLES DE TRABAJO
// ---------------------------------------------------------------
dcl-s wNeto     packed(15:2);
dcl-s wMaxRet   packed(13:0);
dcl-s wTope     packed(13:0);
dcl-s wMonto    packed(13:0);
dcl-s wMeses    int(10);
dcl-s wFecVal   date;
dcl-s wDiaSem   int(10);

// TABLA DE FESTIVOS (VER **CTDATA FES AL FINAL)
dcl-s FES date dim(36) ctdata perrcd(1);

// =================================================================
// PROCESO PRINCIPAL
// =================================================================
chain pIdSol RETCESPF;
if not %found(RETCESPF);
  pCodRes = 'R99';
  *inlr = *on;
  return;
endif;

RSCODRES = *blanks;
RSMONAPR = 0;
RSFECVAL = d'0001-01-01';

// --- VALIDA MONTO SOLICITADO
if SOMONSOL <= 0;
  RSCODRES = 'R04';
  exsr srFin;
endif;

// --- VALIDA MOTIVO
if SOMOTIVO <> 'VI' and SOMOTIVO <> 'ED';
  RSCODRES = 'R01';
  exsr srFin;
endif;

// --- SALDO NETO Y MAXIMO A RETIRAR
exsr srNeto;

// --- TOPE SEGUN MOTIVO
select;
  when SOMOTIVO = 'VI';
    exsr srVivienda;
  when SOMOTIVO = 'ED';
    exsr srEducacion;
endsl;

// --- MONTO FINAL
wMonto = SOMONSOL;
if wTope < wMonto;
  wMonto = wTope;
endif;

if wMonto = SOMONSOL;
  RSCODRES = 'A00';
else;
  RSCODRES = 'A01';
endif;

RSMONAPR = wMonto;

exsr srFecVal;
RSFECVAL = wFecVal;

exsr srFin;

// =================================================================
// SUBRUTINAS
// =================================================================

// -----------------------------------------------------------------
// srNeto: SALDO NETO DE EMBARGOS Y MAXIMO PERMITIDO
// CRV 03/02/2016: SE USA %ABS PORQUE EL PGM CAIA CON MCH1210
//                 CUANDO EL EMBARGO SUPERABA EL SALDO
// -----------------------------------------------------------------
begsr srNeto;
  wNeto = %abs(SOSALDO - SOEMBARG);

  if wNeto = 0;
    RSCODRES = 'R03';
    exsr srFin;
  endif;

  wMaxRet = wNeto * PCT_MAX;
endsr;

// -----------------------------------------------------------------
// srVivienda: ANTIGUEDAD MINIMA EN MESES
// -----------------------------------------------------------------
begsr srVivienda;
  wMeses = (%subdt(SOFECRAD : *years) - %subdt(SOFECAFI : *years)) * 12
         + (%subdt(SOFECRAD : *months) - %subdt(SOFECAFI : *months));

  if wMeses < MESES_VIV;
    RSCODRES = 'R02';
    exsr srFin;
  endif;

  wTope = wMaxRet;
endsr;

// -----------------------------------------------------------------
// srEducacion: TOPE POR VALOR DE MATRICULA CERTIFICADA (LAG 2014)
// -----------------------------------------------------------------
begsr srEducacion;
  wTope = wMaxRet;
  if SOMATRIC < wTope;
    wTope = SOMATRIC;
  endif;
endsr;

// -----------------------------------------------------------------
// srCalamidad: CALAMIDAD DOMESTICA - TOPE 50% DEL MAXIMO
// JPM 20/11/2017: PENDIENTE CONCEPTO JURIDICA. NO ACTIVAR.
// -----------------------------------------------------------------
begsr srCalamidad;
  wTope = wMaxRet * 0.50;
endsr;

// -----------------------------------------------------------------
// srFecVal: FECHA DE VALORACION
// SI SE RADICA DESPUES DEL DIA DE CORTE SE VALORA EL SIGUIENTE
// DIA HABIL (NI SABADO, NI DOMINGO, NI FESTIVO)
// -----------------------------------------------------------------
begsr srFecVal;
  wFecVal = SOFECRAD;

  if %subdt(SOFECRAD : *days) > DIA_CORTE;
    wFecVal = SOFECRAD + %days(1);
    wDiaSem = %rem(%diff(wFecVal : DOMINGO_REF : *days) : 7);

    dow wDiaSem = 0 or wDiaSem = 6 or %lookup(wFecVal : FES) > 0;
      wFecVal = wFecVal + %days(1);
      wDiaSem = %rem(%diff(wFecVal : DOMINGO_REF : *days) : 7);
    enddo;
  endif;
endsr;

// -----------------------------------------------------------------
// srFin: GRABA RESULTADO Y TERMINA
// -----------------------------------------------------------------
begsr srFin;
  update RETCESR;
  pCodRes = RSCODRES;
  *inlr = *on;
  return;
endsr;

**CTDATA FES
2023-01-01
2023-01-09
2023-03-20
2023-04-06
2023-04-07
2023-05-01
2023-05-22
2023-06-12
2023-06-19
2023-07-03
2023-07-20
2023-08-07
2023-08-21
2023-10-16
2023-11-06
2023-11-13
2023-12-08
2023-12-25
2024-01-01
2024-01-08
2024-03-25
2024-03-28
2024-03-29
2024-05-01
2024-05-13
2024-06-03
2024-06-10
2024-07-01
2024-07-20
2024-08-07
2024-08-19
2024-10-14
2024-11-04
2024-11-11
2024-12-08
2024-12-25
