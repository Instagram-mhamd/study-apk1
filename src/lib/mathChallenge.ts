export interface MathProblem {
  expression: string;
  answer: number;
}

function randomInt(min: number, max: number): number {
  return Math.floor(Math.random() * (max - min + 1)) + min;
}

/**
 * يولّد تمرين رياضيات عشوائي مطابق لمنطق MathChallengeDialog.kt:
 * ضرب عددين من خانتين + أو - عدد من 3 خانات، مثال: (47 × 18) + 365
 */
export function generateMathProblem(previousAnswer?: number): MathProblem {
  let problem: MathProblem;
  do {
    const a = randomInt(14, 88);
    const b = randomInt(12, 48);
    const c = randomInt(120, 898);
    const useSubtraction = Math.random() < 0.45 && a * b > c + 50;

    if (useSubtraction) {
      problem = {
        expression: `(${a} × ${b}) - ${c} = ?`,
        answer: a * b - c,
      };
    } else {
      problem = {
        expression: `(${a} × ${b}) + ${c} = ?`,
        answer: a * b + c,
      };
    }
  } while (previousAnswer !== undefined && problem.answer === previousAnswer);

  return problem;
}
