export type Results<T> = { items: T[]; hasMore: boolean };
type Bucket = {
  key: string;
  doc_count: number;
  amount: { value: number };
  key_as_string: string;
};
type Series = { buckets: Bucket[] };
export type RankedMember = {
  member: string;
  observed: string;
  scores: number[];
  percentiles: number[];
  ranks: number[];
};
export type Rankings = {
  date: string;
  zone: string;
  today: string;
  snapshot: string;
  budget: number;
  comparison: {
    eligible: number;
    pending: number;
    common: number;
    version: string;
    forestVersion: string;
    unique: number[];
    overlaps: number[][];
    weights: number[];
    rows: RankedMember[];
  };
};
export type Overview = {
  enabled: boolean;
  open: number;
  unavailable: string[];
  pipeline: { latest: string | null; pending: number; failed: number };
  summary?: { kinds: Series; rooms: Series; trend: Series };
};
export type Observation = {
  id: string;
  happened: string;
  member: string;
  room?: string;
  kind: string;
  outcome: string;
  amount: number;
};
type Features = {
  holds: number;
  expired: number;
  cancelled: number;
  confirmed: number;
  rejected: number;
  rooms: number;
  repeats: number;
  meanGap: number;
  deviation: number;
};
export type Assessment = {
  id: string;
  member: string;
  observed: string;
  version: number;
  state: string;
  disposition: string | null;
  evidence: {
    hour: Features;
    day: Features;
    shortWindow: Features;
    rules: number;
    fuzzy: { score: number; weights: Record<string, number> };
    contributions: Record<string, number>;
    version: string;
  };
  forest: { score: number; median: number[]; version: string } | null;
};
