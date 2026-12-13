import { InstrumentSymbol } from '../types/orderflow';

export interface InstrumentMeta {
  symbol: InstrumentSymbol;
  label: string;
  segment: 'NSE_FNO' | 'BSE_FNO' | 'MCX_COMM';
  maxDepthLevels: 20 | 5;
}

export const INSTRUMENTS: InstrumentMeta[] = [
  { symbol: 'NIFTY', label: 'NIFTY', segment: 'NSE_FNO', maxDepthLevels: 20 },
  { symbol: 'BANKNIFTY', label: 'BANKNIFTY', segment: 'NSE_FNO', maxDepthLevels: 20 },
  { symbol: 'FINNIFTY', label: 'FINNIFTY', segment: 'NSE_FNO', maxDepthLevels: 20 },
  { symbol: 'SENSEX', label: 'SENSEX', segment: 'BSE_FNO', maxDepthLevels: 5 },
  { symbol: 'BANKEX', label: 'BANKEX', segment: 'BSE_FNO', maxDepthLevels: 5 },
  { symbol: 'CRUDEOIL', label: 'CRUDE', segment: 'MCX_COMM', maxDepthLevels: 5 },
  { symbol: 'NATURALGAS', label: 'NATGAS', segment: 'MCX_COMM', maxDepthLevels: 5 },
];
