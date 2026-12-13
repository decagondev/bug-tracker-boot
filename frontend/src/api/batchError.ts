import { ApiError, type Problem } from './client.ts';

/** A refused batch (bulk bugs, components, people), with the form row each item sent came from. */
export class BatchError extends ApiError {
  readonly rowOf: readonly number[];

  constructor(status: number, problem: Problem | undefined, rowOf: readonly number[]) {
    super(status, problem);
    this.name = 'BatchError';
    this.rowOf = rowOf;
  }
}
