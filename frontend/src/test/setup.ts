import "@testing-library/jest-dom/vitest";
import "@/i18n";
import { cleanup, configure } from "@testing-library/react";
import { afterEach } from "vitest";

// The first test of a file also pays for transforming its lazy routes; under a parallel full run
// that alone can pass findBy's default 1 s.
configure({ asyncUtilTimeout: 3000 });

afterEach(() => cleanup());
