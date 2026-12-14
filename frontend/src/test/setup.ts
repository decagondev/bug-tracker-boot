import { configure } from '@testing-library/dom';

// A screen's first render in a test file also loads its modules; on a busy machine that passes the
// library's one second. Five seconds only ever costs a failing test time.
configure({ asyncUtilTimeout: 5000 });
