# CS6451 Part 2 — report template

Car Rental Management System  
KISS Solutions Plc.  
Team: Jagruti Badgujar 26352893; Snehal Patil 26197111; Thomas Leavy 15151832; Yuefeng Zhu 26101238  
CS6451 Advanced Software Design, University of Limerick  
Autumn Semester 2026–2027

Deadline: 23:59 Thursday 10 December 2026.  
Marked writing has two hard caps: the monolith description is **2 pages maximum**, and the porting approach is **5 pages maximum**. A full report of about 15 pages, plus the lecture slides as an appendix, is enough. Do not paste this template’s instructions into the submission. Square brackets are work the team still has to do.

Use the decomposition method the team already presented in the guest lecture. The appendix has to be those slides. The sentences below cite only Service Cutter, Dragoni et al., and MicroValid, and only for claims those papers make. If the lecture was a different paper, replace the Service Cutter sentences. Do not leave them in.

---

## 1. The Part 1 monolith (2 pages maximum, including both diagrams) — 1 mark

The Part 1 system is one Spring Boot process. Sign-in, fleet, eligibility, booking, pricing and payment run in `org.roam.rental`. The React site calls that process over HTTP `/api` and does not hold the rental rules. A repository is the only class that talks to Cloudflare D1. Dragoni et al. (2017) define a monolith as an application whose modules cannot be executed independently. That definition fits this system: the packages share one process and one database.

[One paragraph. Name the packages and the two key use cases, Reserve a vehicle and Close a returned car. Say which package calls which. Do not retell the whole Part 1 report.]

[Figure: architecture diagram of the monolith, from Part 1.]

[Figure: class diagram of the monolith. Use the core class diagram. It does not need every class.]

---

## 2. From the monolith to microservices (5 pages maximum) — 4 marks

### 2.1 Properties of a microservice architecture

Dragoni et al. (2017) define a microservice as a cohesive, independent process interacting via messages, and a microservice architecture as a distributed application in which every module is a microservice. They treat a service as independently deployable only when it can be changed on its own schedule, and they state that this depends on automated delivery. They also state that the style brings problems inherited from distributed systems and from service-oriented architecture.

[Apply those three claims to Roam. A split that still shares one D1 database is not, on their definition, a set of microservices, because they expect each service to have its own persistence. Say so if that is what was built. Do not call a shared database an independent service.]

### 2.2 The approach

[Name the paper from the guest lecture in the first sentence.]

If the lecture was Service Cutter, the following may be used, because it is what Gysel et al. (2016) claim. They define service decomposition as identifying a set of services and assigning every nanoentity to exactly one of them. A nanoentity is one of three resources: data, an operation, or an artifact. A coupling criterion is a reason why two nanoentities should or should not belong to the same service. They group 16 criteria into four categories: cohesiveness, compatibility, constraints, and communication. The communication category is about the technical cost of a remote call. They describe the catalogue as comprehensive, but not complete. Coupling information is drawn from artifacts such as domain models and use cases, drawn as an undirected weighted graph, and clustered. The result is a candidate service cut, not a deployed system. They state that the method is meant to support the architect’s decision, not to make it, and that most but not all of their test scenarios produced an appropriate cut.

[Then show the steps on this monolith, with examples, still inside the five-page cap.]

1. [Which Roam classes, fields and operations were treated as nanoentities. Give a short table, not every field.]
2. [Which coupling criteria were scored, and why those scores fit this system. Example: a use case that runs inside one request is a cohesiveness argument for keeping its nanoentities together. A remote call on the reserve path is a communication cost.]
3. [The cut that came out. Name the services and what each owns.]
4. [What the team changed after looking at the cut, and why. Gysel et al. (2016) present the cut as a candidate and say the method supports the decision rather than making it.]

### 2.3 What the cut does to this system

[Two examples from the code, argued rather than described.]

- Reserve a vehicle currently calls eligibility, pricing, a free car, and a card hold inside `BookingService.create`. [Say which of those calls stay inside one service and which become remote calls. A remote call can fail on its own. Say what the reserve does when pricing or the card hold does not answer.]
- Close a returned car prices the return and then settles the card. [Say whether pricing and payment are one service or two, and what is lost if they are split.]

---

## 3. Architecture of the microservices — 2 marks

[One diagram. Every runtime process, and the database each one owns. Arrows are calls, labelled with the operation, for example `hold` or `simulate`. If two services share one database, draw that shared database. Do not draw a database per service unless each service has its own.]

[One paragraph. Read the diagram against Dragoni et al. (2017): which services are independently deployable, and which are not.]

---

## 4. Implementation excerpts — 3 marks

[Three short excerpts are enough. Each one needs the claim it illustrates, then the code, then one sentence on the limit.]

1. [A service boundary: the interface the caller sees, and the class that used to do this work inside the monolith.]
2. [A remote call that replaced an in-process call. Show the failure path.]
3. [Persistence: one service writing only the data it owns, or an explicit shared table if ownership was not split.]

---

## 5. Quality of the microservices — 3 marks

Cojocaru, Uta and Oprescu (2019) assess a decomposition on three attributes: granularity, coupling and cohesion. Granularity compares service size, by nanoentity count and, where source code exists, by lines of code. Coupling compares outward dependencies and looks for cycles with strongly connected components. Cohesion compares how entities, relations, responsibilities and names are spread across services. They compare services with each other through the coefficient of variation. They do not set a pass mark. A score flags an outlier inside this system. It does not show that the system would survive a failure in production.

[Report the numbers calculated for this cut. State the input. MicroValid reads a Service Cutter model. If that model was not built, do not cite MicroValid scores that were not produced. Use the same three attributes on a count made from the code, and say that the count is yours.]

[Table: service, nanoentities or classes, outward calls, lines of code.]

[One critical paragraph. Name the outlier. Example questions: Is one service still most of the monolith? Does reserve still need four other services before it can finish? Does a cycle mean two services should have stayed one?]

---

## 6. Evaluation of the approach — 2 marks

[Answer these. Keep it to about one page.]

- What did the method make visible in this monolith that the package diagram did not?
- What did it miss? Gysel et al. (2016) say their catalogue is not complete. [Name one Roam rule their criteria do not capture, if that is true of the method you used.]
- Where did the team override the cut? That override is part of the result, not a failure to follow the paper.
- Would you use the same method on a larger system? [One reason for, one reason against.]

---

## 7. Contributions (pass/fail)

One short paragraph each. Name the services and the report sections that person wrote. Implementation and writing both have to be shared across the team.

Thomas Leavy. [Fleet service, and which report sections.]

Yuefeng Zhu. [Pricing service, pipeline, and which sections.]

Jagruti Badgujar. [Customer and payment services, and which sections.]

Snehal Patil. [Booking service, diagrams, and which sections.]

---

## 8. Reflection (pass/fail)

Each person writes their own. What you learned, what the project was worth, what worked, and what did not. Do not draft these with a tool and paste the reply.

---

## 9. Generative AI prompts (pass/fail)

List the prompts actually used, under the person’s name and the tool. Prompts about diagrams, decomposition and code fit the brief. Do not include a prompt that asks the tool to draft the report or a reflection.

---

## 10. References (pass/fail)

Cite the decomposition paper you used, Dragoni et al. if you use their definitions, and Cojocaru, Uta and Oprescu if you use their three attributes. Part 1 sources stay in the Part 1 report unless this report relies on them.

Dragoni, N., Giallorenzo, S., Lafuente, A.L., Mazzara, M., Montesi, F., Mustafin, R. and Safina, L. (2017) ‘Microservices: yesterday, today, and tomorrow’, in Mazzara, M. and Meyer, B. (eds) *Present and ulterior software engineering*. Cham: Springer. https://doi.org/10.1007/978-3-319-67425-4_12

Gysel, M., Kölbener, L., Giersche, W. and Zimmermann, O. (2016) ‘Service Cutter: a systematic approach to service decomposition’, in Aiello, M., Johnsen, E.B., Dustdar, S. and Georgievski, I. (eds) *Service-oriented and cloud computing*. Lecture Notes in Computer Science, vol. 9846. Cham: Springer. https://doi.org/10.1007/978-3-319-44482-6_12

Cojocaru, M., Uta, A. and Oprescu, A. (2019) ‘MicroValid: a validation framework for automatically decomposed microservices’, *2019 IEEE International Conference on Cloud Computing Technology and Science (CloudCom)*, Sydney, pp. 78–86. https://doi.org/10.1109/CloudCom.2019.00023

---

## Appendix

The slides from the team’s guest lecture on an approach from a monolith to microservices.
