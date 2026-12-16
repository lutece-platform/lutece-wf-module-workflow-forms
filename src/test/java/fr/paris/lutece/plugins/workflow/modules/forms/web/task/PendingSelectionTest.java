/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.web.task;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.portal.service.spring.SpringContextService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The selection being built on a configuration screen belongs to one administrator and one task
 */
public class PendingSelectionTest extends LuteceTestCase
{
    /**
     * A selection made on a task is found again on that task only, and only by the administrator who made it
     */
    public void testSelectionIsKeptPerTaskAndPerAdministrator( )
    {
        MockHttpSession sessionAdmin1 = new MockHttpSession( );
        MockHttpSession sessionAdmin2 = new MockHttpSession( );
        Object component = new Object( );
        ITask task1 = task( 1 );
        ITask task2 = task( 2 );

        EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
        configValue.setCode( "question_12" );
        configValue.setResponse( "Au chomage" );
        PendingSelection.store( request( sessionAdmin1 ), component, task1, configValue );

        EditFormResponseConfigValue found = PendingSelection.load( request( sessionAdmin1 ), component, task1 );
        assertEquals( "question_12", found.getCode( ) );
        assertEquals( "Au chomage", found.getResponse( ) );

        assertNull( "another task of the same administrator", PendingSelection.load( request( sessionAdmin1 ), component, task2 ).getCode( ) );
        assertNull( "the same task for another administrator", PendingSelection.load( request( sessionAdmin2 ), component, task1 ).getCode( ) );
        assertNull( "another configuration screen", PendingSelection.load( request( sessionAdmin1 ), "another component", task1 ).getCode( ) );
    }

    /**
     * Without a session nothing is selected yet
     */
    public void testNoSessionGivesAnEmptySelection( )
    {
        EditFormResponseConfigValue found = PendingSelection.load( new MockHttpServletRequest( ), new Object( ), task( 1 ) );

        assertNull( found.getForm( ) );
        assertNull( found.getCode( ) );
    }

    private static MockHttpServletRequest request( MockHttpSession session )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setSession( session );
        return request;
    }

    private static ITask task( int nIdTask )
    {
        ITask task = SpringContextService.getBean( "workflow-forms.editFormResponseTask" );
        task.setId( nIdTask );
        return task;
    }
}
