# Technical and research report

The report is written in LaTeX, one file per chapter, so several of us can work on it at the same time
without merge conflicts. `report.tex` only holds the layout and includes the chapters.

## Who writes what

| File | Chapter | Who | For |
|---|---|---|---|
| `chapters/introduction.tex` | 1. Introduction | Teodora | 4 Jan (done) |
| `chapters/related-work.tex` | 2. Related work | Teodora, Ianis | 4 Jan (done) |
| `chapters/architecture.tex` | 3. System architecture | Teodora; Alexandra (3.6 Deployment) | 4 Jan |
| `chapters/models.tex` | 4. Detection models and their evaluation | Ianis | 11 Jan |
| `chapters/testing.tex` | 5. Quality and testing | Federica, Alexandra, Ianis | 11 Jan |
| `chapters/student-practice.tex` | 6. The student practice mode | Federica, Teodora | 11 Jan |
| `chapters/conclusions.tex` | 7. Conclusions and future work | Teodora | 11 Jan |
| `chapters/references.tex` | References | everyone | — |

The places still to write are marked with `\todo{Name: ...}` and show up as orange boxes in the PDF.
Delete the `\todo` when your part is written.

## How to work on it

1. Create a branch from `main`, for example `ianis/report-models`.
2. Edit **only your own chapter file**. You can do this in IntelliJ or directly on GitHub (open the file, click the pencil).
3. Open a pull request to `main`. The **Report** workflow builds the PDF; open the run in the *Actions* tab
   (or *Checks* in the PR) and download the `report-pdf` artifact to see the result.
   If the build fails, the log shows the line with the LaTeX error.
4. Teodora reviews and merges.

## Writing rules

- English, short sentences, the same terms as in the code (`FractureAnalysisFacade`, `DetectionModel`, ...).
- Every number comes from something we can show: a test run, the JaCoCo report, a load test, a paper.
- Cite a paper with `\cite{key}`; add new entries at the end of `chapters/references.tex`.
- Figures go in `docs/report/figures/` and are included with `\includegraphics[width=\linewidth]{figures/name}`.
- Tables: copy the style of Table 1 (`tabularx`, `\toprule`/`\midrule`/`\bottomrule`).

## Building on your own machine (optional)

With a LaTeX distribution installed (MiKTeX or TeX Live): `cd docs/report` and `latexmk -pdf report.tex`.
