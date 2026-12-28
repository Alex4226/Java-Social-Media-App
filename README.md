========================================================================
LABORATOR 9 - MAP: OBSERVER SI CONCURENTA
Retea de Socializare - autentificare, chat si notificari in timp real
========================================================================

1. RULARE
------------------------------------------------------------------------
- Baza de date: scripturile de la LABORATOR 8 (mai jos), apoi, in ordine:
    1) sql/lab9_auth.sql      - coloanele username (unic) si password
    2) VACUUM ANALYZE users;  - rulat separat, nu in acelasi bloc
    3) sql/lab9_messages.sql  - tabelele messages, message_recipients
    4) sql/demo_lab9.sql      - aduce datele de demo la starea initiala;
                                se ruleaza inainte de fiecare demo
  Daca se ruleaza din nou demo_lab8.sql, userii de demo sunt recreati fara
  cont; demo_lab9.sql le reface conturile.
- Aplicatia:   ./gradlew run
- Testele:     ./gradlew test
- Javadoc:     ./gradlew javadoc  (rezultatul in build/docs/javadoc)
- Conturi: ana, bogdan, carmen, ... (userii de demo) si user<id> pentru
  userii din seed (ex. user9833); parola tuturor: parola123.

2. FERESTRE
------------------------------------------------------------------------
- Login: ramane deschisa, ca sa se poata autentifica mai multi utilizatori.
  Butonul Administrare deschide fereastra din laboratoarele 7 si 8.
- Fereastra utilizatorului (una pentru fiecare utilizator autentificat):
  prietenii paginat, cererile primite, trimiterea unei cereri si chat-ul.
- Chat: click pe un prieten deschide conversatia.
    - bifele din coloana "+" trimit mesajul si altor prieteni; raman
      bifate la schimbarea paginii si se golesc dupa trimitere;
    - Raspunde e activ doar pe un mesaj primit; raspunsul merge doar la
      prietenul din conversatie si apare cu "Re: ...".

3. OBSERVER
------------------------------------------------------------------------
| Eveniment          | Emis de              | Cand                       | Cine reactioneaza                    |
|--------------------|----------------------|----------------------------|--------------------------------------|
| MessageEvent       | MessageService       | dupa salvarea mesajului    | destinatarul: adauga mesajul in      |
|                    |                      |                            | conversatia deschisa, fara recitire  |
| FriendRequestEvent | FriendRequestService | NEW                        | destinatarul: "Cereri noi (n)"       |
|                    |                      | ACCEPTED                   | ambii: reincarca pagina de prieteni  |
|                    |                      | REJECTED                   | destinatarul: reincarca cererile     |
------------------------------------------------------------------------
- Fiecare fereastra ignora evenimentele care nu o privesc.
- La inchidere (setOnCloseRequest) controller-ul apeleaza removeObserver.
  Observerii sunt campuri, ca sa fie scos exact obiectul inregistrat.
- Listele de observeri sunt CopyOnWriteArrayList: notificarile vin de pe
  firele executorului, iar ferestrele se inchid pe firul JavaFX.

4. TRIMITEREA ASINCRONA
------------------------------------------------------------------------
- Un singur ExecutorService (4 fire), creat in StartApplication.start() si
  oprit cu shutdown() in stop().
- CompletableFuture.supplyAsync(..., executor) asteapta 3 secunde si
  salveaza mesajul; rezultatul e tratat in thenAccept, erorile in
  exceptionally. Nu se foloseste get() sau join().
- Mesajul apare imediat cu "se trimite...", apoi cu ora trimiterii. La
  eroare (ex. baza de date oprita) apare "netrimis" si un MessageAlert.
- Interfata se modifica doar pe firul JavaFX, prin Platform.runLater.

5. REGULI SI BAZA DE DATE
------------------------------------------------------------------------
- Regulile sunt in service, nu in controller: AuthService verifica parola
  (hash SHA-256), MessageService verifica destinatarii (doar prieteni),
  textul nevid si ca se raspunde doar la un mesaj primit.
- Mesajul si destinatarii lui se salveaza intr-o singura tranzactie.
- Conversatia dintre doi utilizatori se citeste cu un singur SELECT,
  ordonat dupa data, cu tot cu destinatari si mesajul la care se raspunde.

6. DATE DE DEMO (sql/demo_lab9.sql)
------------------------------------------------------------------------
- Ana: 4 prieteni (Bogdan, Carmen, Dan, Irina), 2 pagini la page.size=3;
  cerere primita, in asteptare, de la Elena.
- Conversatia Ana - Bogdan: 4 mesaje, dintre care 2 raspunsuri si un mesaj
  trimis si lui Carmen.
- Gabriela: cerere in asteptare de la Ana; dupa ce o accepta, Ana ii poate
  scrie.


========================================================================
LABORATOR 8 - MAP: RAPOARTE, STREAM-URI SI TESTE MOCKITO
Retea de Socializare - volum mare de date (500k useri, 5M prietenii)
========================================================================

1. RULARE
------------------------------------------------------------------------
- Configurare: se copiaza config.example.properties in config.properties
  (repository.type=database, db.url, db.user, db.password, page.size).
- Baza de date (PostgreSQL, baza socialnetwork), in aceasta ordine:
    1) sql/friend_requests.sql   - tabela friend_requests (din Lab 7)
    2) sql/seed_lab8.sql         - 500.000 users, ~5.500.000 friendships,
                                   ~1.000.000 friend_requests (~11 min);
                                   ATENTIE: TRUNCATE pe toate tabelele
    3) sql/indexes_lab8.sql      - indexurile folosite de query-uri
    4) sql/demo_lab8.sql         - userii de demo (email @demo.ro),
                                   re-rulabil
    5) VACUUM ANALYZE friendships;
- Aplicatia:   ./gradlew run      (JVM limitat la -Xmx256m)
- Testele:     ./gradlew test     (11 teste, fara baza de date)
- Javadoc:     ./gradlew javadoc  (rezultatul in build/docs/javadoc)

2. RAPOARTE (service.RaportService, fereastra Rapoarte din GUI)
------------------------------------------------------------------------
| Raport | Ce afiseaza                         | Date aduse din DB             | Stream-uri principale                       |
|--------|-------------------------------------|-------------------------------|---------------------------------------------|
| R1     | prietenii + cereri trimise/primite  | prieteniile si cererile       | Stream.concat, toMap, sorted(comparing)     |
|        | ale userului intr-o perioada,       | userului in [de la, pana la)  |                                             |
|        | cronologic                          | + userii implicati (findByIds)|                                             |
| R2     | top N useri dupa nr. de prieteni,   | numararea in SQL (GROUP BY,   | toMap, sorted(reversed().thenComparing),    |
|        | la egalitate dupa nume              | FETCH FIRST n ROWS WITH TIES) | limit(n)                                    |
| R3     | sugestii: prietenii prietenilor,    | reteaua userului: prieteniile | groupingBy(user -> Set<prieteni>), flatMap, |
|        | dupa nr. de prieteni comuni         | prietenilor lui (1 query)     | groupingBy(identity(), counting())          |
| R4     | cereri pe status, prietenii noi     | cererile si prieteniile       | groupingBy(status, counting()),             |
|        | pe luni (PieChart + BarChart)       | userului                      | groupingBy(YearMonth, TreeMap::new, ...)    |
------------------------------------------------------------------------
- Rezultatele sunt record-uri (pachetul domain.reports): ActivityEvent,
  UserStat, FriendSuggestion, StatusCount, MonthlyCount, UserStatistics.
- In RaportService nu exista bucle; rezultatele se obtin cu collect.
- GUI: perioada invalida, data lipsa si raportul gol se afiseaza cu
  MessageAlert. R2 (singurul raport global) ruleaza pe un Task, ca
  fereastra sa nu se blocheze.

3. PERFORMANTA LA VOLUM MARE
------------------------------------------------------------------------
- Baza de date filtreaza si agrega (WHERE pe coloane indexate, LIMIT,
  GROUP BY); Java aduce doar randurile afisate. Nu se foloseste getAll()
  pe repository-urile DB si nu exista cate un SELECT pentru fiecare user.
- Conditiile "id1 = ? OR id2 = ?" sunt scrise ca doua ramuri UNION ALL,
  fiecare cu indexul ei.
- Indexuri: PK friendships(id1, id2), friendships_id2_idx,
  friend_requests_from_idx (from_id),
  friend_requests_to_status_idx (to_id, status),
  users_full_name_idx (cautarea dupa nume, LIKE 'prefix%').
- Corectii fata de Lab 7: fara incarcarea tuturor prieteniilor la
  pornire, verificarea cererii PENDING direct in SQL, cautare de
  destinatar dupa nume (LIMIT 20) in loc de ComboBox cu toti userii,
  stergerea userului prin ON DELETE CASCADE.

4. TESTE (src/test/java)
------------------------------------------------------------------------
- service.FriendRequestServiceTest: JUnit 5 + Mockito 5 (@Mock, when,
  verify). Toate repository-urile sunt mock-uri; SocialNetworkService
  este real, construit peste ele. 8 teste: cerere catre sine, cerere
  duplicata PENDING, acceptare (APPROVED + prietenia salvata), respingere
  (REJECTED + verify(..., never()) pe salvarea prieteniei), cerere
  valida, cerere catre un prieten, raspuns de la alt user, cerere deja
  rezolvata.
- test.FunctionalRefactoringTest: testele din Lab 4 (repository-uri in
  memorie).
- Testele ruleaza pe classpath (fara module-info in src/test); agentul
  Mockito e dat explicit JVM-ului de test in build.gradle.

5. DATE DE DEMO (sql/demo_lab8.sql)
------------------------------------------------------------------------
- Ana Popescu (ana@demo.ro): R1 pe 2026 = 12 evenimente; R3 = Elena 3,
  Florin 2, Gabriela 1; R4 = PENDING 2, APPROVED 4, REJECTED 2.
- Perioada fara activitate pentru Ana: 01.06.2026 - 31.08.2026.
- Ion Singur (ion@demo.ro): fara prieteni si fara cereri.


========================================================================
LABORATOR 4 - MAP: PROGRAMARE FUNCTIONALA, STREAM API SI REFACTORIZARE
========================================================================

1. TABEL COMPARATIV BUCLE INLOCUITE CU STREAM API
------------------------------------------------------------------------
| Nr | Clasa                  | Metoda                  | Inainte (Procedural)       | Dupa (Stream API / Functional)                  |
|----|------------------------|-------------------------|----------------------------|-------------------------------------------------|
| 1  | SocialNetworkService   | computeNextUserId       | for-each peste userRepo    | .map(User::getId).max().map(+1).orElse(1L)      |
| 2  | SocialNetworkService   | removeUser              | 2 bucle for (filtrare+del) | .filter().map().collect().forEach(delete)       |
| 3  | SocialNetworkService   | buildAdjacencyList      | for peste userRepo         | .collect(Collectors.toMap(User::getId, ...))    |
| 4  | SocialNetworkService   | getMostSociableCommunity| for pe componente & noduri | .stream().max(Comparator.comparingInt(...))     |
| 5  | AbstractFileRepository | loadData                | while (reader.readLine())  | Files.lines() + IntStream.range(0, size)        |
| 6  | AbstractFileRepository | writeToFile             | for-each + writer.write()  | Stream.map(this::createEntityAsString) + write  |
| 7  | ConsoleUI              | uiShowUsers / Prietenii | for-each iterare consola   | StreamSupport.stream().forEach(System.out::print)|
------------------------------------------------------------------------

2. INTERFETE FUNCTIONALE UTILIZATE
------------------------------------------------------------------------
- Validator<T> (interfata proprie adnotata @FunctionalInterface):
  Defineste contractul de validare a entitatilor cu metoda default andThen.
- Predicate<T> (java.util.function.Predicate):
  Utilizata in Repository.findAll(Predicate<E>) si in CriteriiUtilizator
  pentru filtrarea dinamica a utilizatorilor, combinata prin and, or, not.
- Function<T, R> (java.util.function.Function):
  Utilizata in RepositoryFactory ca strategie Map<String, Function<...>>
  pentru instantierea repository-urilor eliminand instructiunea switch.
- Consumer<T> (java.util.function.Consumer):
  Utilizata implicit in operatiile forEach terminale (ex: System.out::println,
  friendshipRepo::delete).
- Comparator<T> (java.util.Comparator):
  Utilizata in selectarea componentei conexe maxime:
  Comparator.comparingInt(comp -> computeLongestPathInComponent(comp, adjList)).

3. REFERINTE LA METODE (TOATE CELE 4 TIPURI)
------------------------------------------------------------------------
- Metoda statica:
  CriteriiUtilizator::faraPrieteni
  Objects::nonNull
- Metoda de instanta a unui obiect arbitrar:
  User::getId
  Long::compareTo
- Metoda de instanta a unui obiect particular:
  System.out::println
  this::createEntityAsString
  friendshipRepo::delete
- Constructor:
  InMemoryRepository::new

4. JUSTIFICARI DE DESIGN SI ARHITECTURA
------------------------------------------------------------------------
a) Decizia Optional la nivel de Repository vs Service:
Interfata Repository pastreaza returnarea valorii null in metodele CRUD de
baza (find, add, delete, update), respectand contractul canonic si evitand
overhead-ul la nivelul structurilor de stocare interne.
Optional este utilizat la nivelul stratului Service (SocialNetworkService),
impachetand rezultatele (Optional.ofNullable(repo.find(id))) pentru
a forta tratarea cazurilor de absenta cu orElse, orElseThrow si a elimina
complet NullPointerException in logica de business.

b) Pastrarea Template Method in AbstractFileRepository:
S-a optat pentru pastrarea sablonului Template Method (extractEntity si
createEntityAsString ca metode abstracte) in loc de compozitie cu Function,
deoarece fiecare subtip de repository (UserFileRepository, FriendshipFileRepository)
are o responsabilitate bine delimitata legata de schema de date a fisierului sau,
mentinand ierarhia curata si extensibila.

c) Bucle / Structuri recursive pastrate:
In algoritmul dfsLongestPathFromNode (SocialNetworkService) s-a pastrat
recursivitatea algoritmica cu backtracking (adaugare nod pe drum, explorare
si stergere nod din drum la revenire). Aceasta structura cu stare mutabila locala
este permisa expres in enunt, transformarea ei integrala fiind nenaturala
pentru semantica de backtracking.
========================================================================