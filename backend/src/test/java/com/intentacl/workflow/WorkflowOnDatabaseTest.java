package com.intentacl.workflow;

import com.intentacl.persistence.JdbcChangeSetRepository;
import com.intentacl.persistence.TestDatabases;

/**
 * İş akışının bütün senaryoları (YB-04) bellek yerine veritabanı deposuyla (YB-17). Senaryolar depodan
 * okunan kümeyi servisin döndürdüğüyle karşılaştırdığı için bu, kümenin JSON'a yazılıp okunduğunda
 * hiçbir alanını kaybetmediğini de gösterir.
 */
class WorkflowOnDatabaseTest extends IntentWorkflowServiceTest {

    @Override
    ChangeSetRepository repository() {
        return new JdbcChangeSetRepository(TestDatabases.fresh());
    }
}
